package com.mite.mixin;

import com.mite.content.MiteCtrlState;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 蛋的右键优先级：{@code xm.hasIngestionPriority(item_stack, ctrl) = !ctrl}
 * （{@code xm.java:33-36}）⇒ **不按 Ctrl 右键 = 优先尝试进食**（走向 {@code xm.onItemUseFinish} → 授予
 * {@code kp.eggs}）；拒食或未成功启动摄入则继续投掷；**Ctrl+右键 = 投掷**（{@code xm.onItemRightClick:10-25}）。
 *
 * <p>26.3 {@code EggItem.use:24-39} **无条件投掷**并 override 了 {@code Item.use:203-216}
 * （后者才对带 {@code CONSUMABLE} 的物品 {@code startConsuming}）⇒ 本 mixin 在 HEAD 处按 ctrl 分流。
 *
 * <p><b>登记（待实测）</b>：{@code MiteCtrlState} 是**服务端**缓存（客户端→服务端同步）；
 * 客户端本地按下 Ctrl 时其缓存为空 ⇒ 客户端会**预测进食**、由服务端权威裁决（Ctrl 时服务端投掷并纠正）。
 * 未游戏验证。
 */
@Mixin(EggItem.class)
public class MiteEggUseMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mite$r196EggIngestionPriority(Level level, Player player, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir) {
		if (MiteCtrlState.isCtrlDown(player)) {
			return; // ctrl ⇒ 原版投掷（xm.onItemRightClick）
		}

		ItemStack stack = player.getItemInHand(hand);
		Consumable consumable = stack.get(DataComponents.CONSUMABLE);

		if (consumable != null
				&& player instanceof com.mite.player.MitePlayerData data
				&& player.getFoodData() instanceof com.mite.food.MiteFoodData food
				&& com.mite.food.MiteIngestion.canIngest(player, data, food.mite$stats(), stack)) {
			// uf:2481-2496/2526-2531: refusal is a failed priority attempt, then onItemRightClick throws.
			InteractionResult result = consumable.startConsuming(player, stack, hand);
			if (result.consumesAction()) {
				cir.setReturnValue(result);
			}
		}
	}
}
