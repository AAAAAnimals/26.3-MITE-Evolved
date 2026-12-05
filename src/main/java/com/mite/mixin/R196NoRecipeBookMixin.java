package com.mite.mixin;

import java.util.Collection;
import java.util.Set;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.RecipeBook;
import net.minecraft.stats.ServerRecipeBook;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 没有配方书（1.6.4 无 recipe book；2026-11-12 用户指示“从根源删除”）。服务端侧：
 * <ul>
 *   <li>{@code addRecipes}：永不解锁（进度奖励 / {@code /recipe} / 任何 {@code awardRecipes} 均无效，也不下发解锁包与提示）；</li>
 *   <li>{@code sendInitialRecipeBook}：登录前清空旧存档 {@code known/highlight} 并把四类书全部置为关闭 ⇒ 客户端收到空书；</li>
 *   <li>{@code ServerGamePacketListenerImpl.handlePlaceRecipe} 依赖 {@code contains(id)} ⇒ known 恒空即永不自动摆放配方。</li>
 * </ul>
 * 客户端按钮/面板由 {@code R196NoRecipeBookScreenMixin} 去除；{@link RecipeBook#isOpen} 两端恒 false。
 */
@Mixin(ServerRecipeBook.class)
public abstract class R196NoRecipeBookMixin extends RecipeBook {
	@Shadow @Final protected Set<ResourceKey<Recipe<?>>> known;
	@Shadow @Final protected Set<ResourceKey<Recipe<?>>> highlight;

	@Inject(method = "addRecipes", at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$noRecipeUnlock(Collection<RecipeHolder<?>> recipes, ServerPlayer player, CallbackInfoReturnable<Integer> cir) {
		cir.setReturnValue(0);
	}

	@Inject(method = "sendInitialRecipeBook", at = @At("HEAD"), require = 1)
	private void mite$emptyRecipeBook(ServerPlayer player, CallbackInfo ci) {
		this.known.clear();
		this.highlight.clear();
		for (RecipeBookType type : RecipeBookType.values()) {
			this.setBookSetting(type, false, false);
		}
	}
}
