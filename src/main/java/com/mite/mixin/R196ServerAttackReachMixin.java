package com.mite.mixin;

import com.mite.content.MiteReach;

import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * O-296 B6：**服务端近战距离补上 R196 的实体修正（火球族 +2.0）**。
 *
 * <pre>
 * uj:302-303   public double adjustPlayerReachForAttacking(...) { return reach + 2.0D; }   // 火球族 um/uo/uv
 * uf:2169      FOR_MELEE_ATTACK = adjustPlayerReachForAttacking(1.5 + height + getReachBonus())
 * </pre>
 *
 * <p><b>为什么需要这一层</b>：现代服务端的攻击校验
 * {@code ServerGamePacketListenerImpl.handleAttack:1886} 调 {@code player.isWithinAttackRange(item, AABB, 3.0)} —— 只有
 * **AABB、没有目标实体**，而 +2.0 取决于目标类型（{@code AbstractHurtingProjectile}）⇒ 无法在
 * {@code PlayerReachMixin} 里表达（那里也没有实体）。
 *
 * <p><b>做法</b>：把该调用重定向到本处理器 —— 先跑原来的门（非火球目标行为**完全不变**），仅当它拒绝时，用
 * {@link MiteReach#meleeReach}（**唯一来源**）按目标实体重算：只有目标确实是火球族时，结果才会因为 +2.0 而放宽。
 *
 * <p><b>登记</b>：现代 AABB 距离（{@code bounds.distanceToSqr(eye)}）与 R196 的「射线命中点距离」仍是既有的度量差
 * （`PlayerReachMixin:37` 已登记）；本处理器只补 +2.0 这一个语义。
 */
@Mixin(net.minecraft.server.network.ServerGamePacketListenerImpl.class)
public class R196ServerAttackReachMixin {
	/** {@code handleAttack:1886 this.player.isWithinAttackRange(mainHandItem, targetBounds, 3.0)}。 */
	@Redirect(method = "handleAttack(Lnet/minecraft/network/protocol/game/ServerboundAttackPacket;)V",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/server/level/ServerPlayer;isWithinAttackRange(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/phys/AABB;D)Z"))
	private boolean mite$r196ServerAttackRange(ServerPlayer player, ItemStack weapon, AABB bounds, double buffer,
			ServerboundAttackPacket packet) {
		if (player.isWithinAttackRange(weapon, bounds, buffer)) {
			return true;   // 原门放行：非火球目标与改动前逐位一致
		}

		Entity target = player.level().getEntityOrPart(packet.entityId());

		if (target == null) {
			return false;
		}

		// uj:302-303 + uf:2169 —— 火球族 +2.0（其余目标与上面同一个公式，结果仍为 false）；
		// R196 判据无缓冲项，现代 handleAttack 的 3.0 余量不得叠加（审计 FIX-07-01）。
		double reach = MiteReach.meleeReach(player, target, weapon);

		return bounds.distanceToSqr(player.getEyePosition()) < reach * reach;
	}
}
