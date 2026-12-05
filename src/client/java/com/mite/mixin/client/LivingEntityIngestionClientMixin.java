package com.mite.mixin.client;

import com.mite.food.MiteFoodData;
import com.mite.food.MiteIngestion;
import com.mite.player.MitePlayerData;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@code uf.java:378-389} 的「使用中条件变化取消」，**仅本地客户端**、且在**完成判定之后**：
 *
 * <pre>
 * if (--g == 0) {
 *    this.n();                                   // 完成优先
 * } else if (this.isLocalClient()) {             // 仅本地客户端
 *    ...
 *    if ((action == EAT || action == DRINK) &amp;&amp; !this.canIngest(item)) this.bt();  // 未完成才重判取消
 * }
 * </pre>
 *
 * 现代等价映射：
 * <ul>
 *   <li>{@code LivingEntity.updateUsingItem}（{@code LivingEntity.java:3473-3478}）先执行
 *       {@code --useItemRemaining} 与 {@code completeUsingItem()}；本 mixin 注入在 **RETURN**，
 *       因此顺序与原版一致（完成优先）。</li>
 *   <li>仅 {@link LocalPlayer}（对应 {@code isLocalClient()}）执行取消，服务端不再逐 tick 重判。</li>
 *   <li>{@code getUseItemRemainingTicks() <= 0}（**扣减后**为 0，对应原版 {@code --g == 0}）时不取消。</li>
 *   <li>取消用 {@code gameMode.releaseUsingItem(player)}（{@code MultiPlayerGameMode.java:526-529}），
 *       发送 {@code RELEASE_USE_ITEM} 通知服务端，等价 {@code uf.bt()}。</li>
 * </ul>
 *
 */
@Mixin(LivingEntity.class)
public class LivingEntityIngestionClientMixin {
	@Inject(method = "updateUsingItem", at = @At("RETURN"))
	private void mite$cancelForbiddenIngestionClientSide(ItemStack useItem, CallbackInfo ci) {
		if (!((Object) this instanceof LocalPlayer player)
				|| !(player instanceof MitePlayerData data)
				|| !(player.getFoodData() instanceof MiteFoodData foodData)) {
			return;
		}

		Consumable consumable = useItem.get(DataComponents.CONSUMABLE);

		if (consumable == null) {
			return;
		}

		ItemUseAnimation animation = consumable.animation();

		if (animation != ItemUseAnimation.EAT && animation != ItemUseAnimation.DRINK) {
			return;
		}

		// updateUsingItem 恰好执行一次 --useItemRemaining，故扣前 = 扣后 + 1。
		int post = player.getUseItemRemainingTicks();
		if (post <= 0) {
			// 对应 uf.java:378-389 的 --g==0 分支：本 tick 完成优先，不取消。
			return;
		}

		if (!player.isUsingItem()) {
			return;
		}

		if (!MiteIngestion.canIngest(player, data, foodData.mite$stats(), useItem)) {
			Minecraft minecraft = Minecraft.getInstance();

			if (minecraft.gameMode != null) {
				minecraft.gameMode.releaseUsingItem(player);
			}
		}
	}
}
