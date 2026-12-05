package com.mite.mixin.client;

import com.mite.client.MiteUseButtonDelay;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code uf.setHeldItemInUse:2483-2497} 的「进食/饮水节流」分支：
 *
 * <pre>
 * EnumItemInUseAction action = held.getItemInUseAction(this);
 * if (action == null || !action.isIngestion()) return false;          // EAT/DRINK 门
 * if (!this.canIngest(held)) return false;
 * if (this.isLocalClient() &amp;&amp; !atv.O.c.ingestionEnabled()) {          // 1000ms 窗口
 *    this.cancelRightClick();
 *    return true;                                                      // 消费本次右键、不开始使用
 * }
 * this.setHeldItemInUse();
 * return true;
 * </pre>
 *
 * <p>在 {@code Consumable.startConsuming} 统一检查：普通物品使用和种子放置失败后的进食回落都经过此处。
 * 本地客户端仍在 1000ms 窗口内时返回 {@code InteractionResult.PASS}，不重新启动使用动画。
 *
 * <p><b>登记（适配）</b>：① R196 仅主手（1.6.4 无副手）；现代 {@code useItem} 逐手调用 → 副手同样受门约束；
 * ② 普通消费的既有节流保持；蛋专项先排除本地Ctrl及完整canIngest拒绝，避免提前吞掉投掷回落。
 * 此处只绕过节流，不写服务端Ctrl缓存；EggUse本地Ctrl预测与服务器同步仍需独立运行核验。
 */
@Mixin(Consumable.class)
public class MiteIngestionGateMixin {
	@Inject(method = "startConsuming", at = @At("HEAD"), cancellable = true)
	private void mite$r196IngestionGate(net.minecraft.world.entity.LivingEntity user, ItemStack held,
			InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (!(user instanceof LocalPlayer player)) {
			return;
		}

		Consumable consumable = (Consumable) (Object) this;

		if (consumable == null) {
			return;
		}

		ItemUseAnimation animation = consumable.animation();

		if ((animation == ItemUseAnimation.EAT || animation == ItemUseAnimation.DRINK)
				&& !MiteUseButtonDelay.ingestionEnabled()) {
			if (held.getItem() instanceof net.minecraft.world.item.EggItem) {
				// xm:33-35 / uf:2489-2493: only an allowed ingestion attempt reaches this delay.
				// Read the local key here without writing the server's UUID-keyed Ctrl cache.
				if (net.minecraft.client.Minecraft.getInstance().hasControlDown()) {
					return;
				}
				if (!(player instanceof com.mite.player.MitePlayerData data)
						|| !(player.getFoodData() instanceof com.mite.food.MiteFoodData food)
						|| !com.mite.food.MiteIngestion.canIngest(player, data, food.mite$stats(), held)) {
					return;
				}
			}
			// Waiting consumes this ingestion attempt, so eggs cannot fall through to throwing.
			MiteUseButtonDelay.markCooldownIngestionAttempt();
			cir.setReturnValue(InteractionResult.CONSUME);
		}
	}
}
