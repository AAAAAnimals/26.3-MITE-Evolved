package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.content.MiteReach;
import com.mite.content.MiteToolStats;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 距离（{@code uf.getReach}）——**服务端**侧接入；共享公式在 {@link MiteReach}。
 *
 * <ul>
 *   <li>方块交互 {@code uf:2136-2144} = {@code 2.75F + item.getReachBonus(block, metadata)}（仅对**有效**方块加成）；</li>
 *   <li>实体近战攻击 {@code uf:2169} = {@code 1.5F + height + item.getReachBonus()}`（+ 目标实体调整）；</li>
 *   <li>实体交互 {@code uf:2173} = {@code 2.5F + height + item.getReachBonus(entity)}`（+ 目标实体调整）；</li>
 *   <li>创造 {@code uf:2132-2134} → 两条都得 5.0。</li>
 * </ul>
 *
 * <p><b>为什么需要客户端另开一道门</b>：现代客户端在 {@code Minecraft.handleKeybinds} 的攻击分支只按**物品上的
 * {@code ATTACK_RANGE} 组件**放行（`Minecraft.java:1781-1783`），MITE 物品不带该组件 ⇒ 客户端**不看距离就发包**，
 * 而服务端按 1.5 拒绝 ⇒ 玩家在 1.5–2.5 看到高亮却打不到。客户端那道门见
 * {@code com.mite.mixin.client.MiteClientAttackReachMixin}（与本文共用 {@link MiteReach}）。
 *
 * <p><b>登记（差异）</b>：① 现代只有**一个** {@code entityInteractionRange}（无目标参数）⇒ 该无参路径不含高度优势，
 * 目标相关的修正改在 {@code isWithinEntityInteractionRange(Entity, double)} 里做；AABB-only 重载
 * （容器/村民菜单用 3.0/4.0 缓冲）保持 2.5+加成。② {@code isWithinAttackRange} 只拿到 AABB、拿不到目标实体
 * ⇒ 火球族 {@code +2.0F}（`uj:302-303`）在服务端这道校验里**无法**应用（客户端那道门能，因为那里有实体）。
 * ③ R196 比较「射线命中点距离」（`uf:2209-2211`），端口比较「眼 → AABB 距离」。
 */
@Mixin(Player.class)
public class PlayerReachMixin {
	/**
	 * R196 {@code uf:2173} 的**全局门**：{@code 2.5F}（无目标参数 ⇒ 不含高度项）。**O-178 #1**：canonical
	 * {@code yc:1027-1029 getReachBonus(nn entity) = 0.0F} 且无覆写 ⇒ 此处**不得**再加物品 {@code reach_bonus}；
	 * 带目标的高度项/实体调整在 {@code isWithinEntityInteractionRange} 路径
	 * （{@code MiteReach.withinInteractionReach}）完成。
	 */
	@ModifyReturnValue(method = "entityInteractionRange", at = @At("RETURN"))
	private double mite$r196EntityReach(double original) {
		Player self = (Player) (Object) this;
		return MiteReach.hasExtendedReach(self) ? MiteReach.EXTENDED_REACH : MiteReach.INTERACTION_BASE;
	}

	/** R196 {@code uf:2173} 带目标：补上高度优势与目标实体调整（船 ⇒ 固定 2.5）。 */
	@Inject(method = "isWithinEntityInteractionRange(Lnet/minecraft/world/entity/Entity;D)Z",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196EntityReachWithTarget(Entity entity, double buffer, CallbackInfoReturnable<Boolean> cir) {
		if (entity.isRemoved()) {
			cir.setReturnValue(false);
			return;
		}

		cir.setReturnValue(MiteReach.withinInteractionReach((Player) (Object) this, entity, buffer));
	}

	/** R196 {@code uf:2143} 方块 2.75 + 加成（创造 5.0）。 */
	@ModifyReturnValue(method = "blockInteractionRange", at = @At("RETURN"))
	private double mite$r196BlockReach(double original) {
		Player self = (Player) (Object) this;

		if (MiteReach.hasExtendedReach(self)) {
			return MiteReach.EXTENDED_REACH;
		}

		return 2.75D + MiteToolStats.reachBonus(self.getMainHandItem());
	}

	/** R196 {@code yc.getReachBonus(block, metadata):1023-1025}：仅对**有效**方块加成。 */
	@Inject(method = "isWithinBlockInteractionRange", at = @At("HEAD"), cancellable = true)
	private void mite$r196BlockReachEffectiveOnly(BlockPos pos, double buffer, CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		double reach = com.mite.content.MiteRaycast.getReachForBlock(self, self.level().getBlockState(pos));
		var center = net.minecraft.world.phys.Vec3.atCenterOf(pos);
		for (var point : com.mite.content.MiteRaycast.getBlockReachFromPoints(self, 1.0F)) {
			if ((double) (float) point.distanceTo(center) <= reach) {
				cir.setReturnValue(true);
				return;
			}
		}
		cir.setReturnValue(false);
	}

	/** R196 {@code uf:2169} 近战 1.5 + 高度差 + 加成（服务端攻击距离校验）。 */
	@ModifyReturnValue(method = "isWithinAttackRange", at = @At("RETURN"))
	private boolean mite$r196AttackReach(boolean original, ItemStack weaponItem, AABB aabb, double buffer) {
		Player self = (Player) (Object) this;
		double reach = MiteReach.hasExtendedReach(self)
				? MiteReach.EXTENDED_REACH
				: MiteReach.MELEE_BASE + MiteReach.heightAdvantage(self.getY() - aabb.minY)
						+ MiteToolStats.reachBonus(self.getMainHandItem());
		// R196 uf:2143/2169 的判据是 1.5 + 高度差 + 加成，**没有任何缓冲项**；
		// 现代 ServerGamePacketListenerImpl#handleAttack 传 buffer=3.0（给原版 3.0 reach 留的余量），
		// 直接相加会把近战距离放大到 4.5~6.5 格。这里忽略 buffer（审计 FIX-07-01）。
		double maxRange = reach;
		return aabb.distanceToSqr(self.getEyePosition()) < maxRange * maxRange;
	}
}
