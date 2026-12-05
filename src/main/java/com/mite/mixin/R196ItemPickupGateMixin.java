package com.mite.mixin;

import com.mite.content.MitePickupGate;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * O-306（FS-BUCKET-01）：拾取门（canonical {@code jv.prevent_item_pickup_due_to_held_item_breaking_until}）。
 *
 * <pre>
 * wr:57-66（古金属桶熔毁、且手持被清空）
 *   player.getAsEntityPlayerMP().prevent_item_pickup_due_to_held_item_breaking_until
 *      = System.currentTimeMillis() + 1500L;
 * 消费点：拾取物品时若 now &lt; 该时间戳 ⇒ 不拾取。
 * </pre>
 *
 * <p>端口在 {@code ItemEntity.playerTouch} 的 HEAD 拦截（现代拾取入口）。
 *
 * <p><b>未游戏验证</b>。
 */
@Mixin(ItemEntity.class)
public abstract class R196ItemPickupGateMixin {
	@org.spongepowered.asm.mixin.Unique
	private boolean mite$wasEmptyMainHand;

	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void mite$r196PickupGate(Player player, CallbackInfo ci) {
		this.mite$wasEmptyMainHand = player instanceof ServerPlayer && player.getMainHandItem().isEmpty();
		ItemEntity item = (ItemEntity) (Object) this;
		if (player.isSpectator()) {
			ci.cancel();
			return;
		}
		if (player.getVehicle() instanceof AbstractHorse && item.getY() - player.getY() < -0.5D) {
			ci.cancel();
			return;
		}
		if (player instanceof com.mite.content.MitePortalGrace grace && grace.mite$isPortalGraceActive()) {
			ci.cancel();
			return;
		}
		// canonical ss:205-207：物品着火且接收者 isHarmedByFire() 才拒绝（耐火接收者可以捡）。
		if (item.isOnFire() && !player.fireImmune()) {
			ci.cancel();
			return;
		}
		// A-197 canonical ss:216：canRaycastToEntity —— 物品中心指向接收者脚/0.25/0.5/0.75 三档高度的
		// `for_entity_item_pickup` 方块射线，三处全被挡才拒绝（MiteRaycast.canRaycastToEntity）。
		if (player.level() instanceof ServerLevel serverLevel
				&& !com.mite.content.MiteRaycast.canRaycastToEntity(serverLevel,
						item.getBoundingBox().getCenter(), player)) {
			ci.cancel();
			return;
		}
		if (player.getMainHandItem().isEmpty() && player instanceof MitePickupGate gate
				&& System.currentTimeMillis() < gate.mite$getPickupBlockedUntil()) {
			ci.cancel();
		}
	}

	@Inject(method = "playerTouch", at = @At("TAIL"))
	private void mite$r196PickedUpHeldItemSignal(Player player, CallbackInfo ci) {
		if (!this.mite$wasEmptyMainHand || !(player instanceof ServerPlayer serverPlayer)
				|| player.isSpectator() || player.getMainHandItem().isEmpty()) {
			return;
		}
		ServerPlayNetworking.send(serverPlayer,
				new com.mite.content.MitePickedUpHeldItemPayload(
						com.mite.content.MitePickedUpHeldItemPayload.PICKED_UP_HELD_ITEM));
		this.mite$wasEmptyMainHand = false;
	}
	/** R196 ss.b_ has no modern Stats.ITEM_PICKED_UP award in the successful pickup path. */
	@org.spongepowered.asm.mixin.injection.Redirect(method = "playerTouch", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;awardStat(Lnet/minecraft/stats/Stat;I)V"))
	private void mite$suppressModernPickupStat(Player player, net.minecraft.stats.Stat<?> stat, int amount) {
		// Intentionally no-op: R196 records its achievement/village effects separately.
	}
}

