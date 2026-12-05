package com.mite.mixin;

import com.mite.content.MiteCtrlState;
import com.mite.content.MiteThrownWeb;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code zh.java:21-40}：R196 {@code ItemBlock.onItemRightClick} 的「创造模式 + Ctrl 投蛛网」支。
 *
 * <pre>
 * zh:21  public ItemStack onItemRightClick(abw world, uf player, ItemStack stack) {
 * zh:31     if (!player.inCreativeMode()) {   // 该消耗支是死代码：走到下面 return 的实例恒为创造玩家
 * zh:34        stack.count--;
 * zh:37        world.a(player, "random.bow", 0.5F, 0.4F / (yc.f.nextFloat() * 0.4F + 0.8F));
 * ...
 * zh:40        return this.spawnThrownEntity(world, player, stack);   // 投出 EntityThrownWeb
 * </pre>
 *
 * <p>{@code zh:31-34} 的「非创造则消耗一个」支不移植：进入该 {@code if} 之外的 {@code return}
 * 路径的玩家恒处于创造模式，故 R196 自身即为死代码。
 */
@Mixin(ItemStack.class)
public abstract class R196CobwebCreativeThrowMixin {

	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mite$r196CreativeCobwebThrow(Level level, Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		mite$throwBeforePlacement(level, player, cir);
	}

	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void mite$r196CreativeCobwebThrowOnBlock(UseOnContext context,
			CallbackInfoReturnable<InteractionResult> cir) {
		mite$throwBeforePlacement(context.getLevel(), context.getPlayer(), cir);
	}

	@org.spongepowered.asm.mixin.Unique
	private void mite$throwBeforePlacement(Level level, Player player, CallbackInfoReturnable<InteractionResult> cir) {
		ItemStack stack = (ItemStack) (Object) this;
		if (player == null || !player.isCreative() || !MiteCtrlState.isCtrlDown(player) || !stack.is(Items.COBWEB)) {
			return;
		}

		if (level instanceof ServerLevel serverLevel) {
			MiteThrownWeb.r196PlayerCreativeThrow(serverLevel, player);
		}

		cir.setReturnValue(InteractionResult.SUCCESS);
	}
}
