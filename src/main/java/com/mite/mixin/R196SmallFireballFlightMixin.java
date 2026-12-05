package com.mite.mixin;

import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycastPolicies;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40：R196 小火球飞行 + 命中（canonical {@code uo extends uj}）。
 *
 * <p><b>飞行</b>：策略 {@code setForPiercingProjectile}（{@code uo:43}），由 {@code R196HurtingProjectileFlightMixin}
 * 改用 R196 射线 + R196 加速/阻力次序。
 *
 * <p><b>命中（{@code uo.onImpact:18-28}）**：服务端——
 * <ul>
 *   <li>实体命中：`attackEntityFrom(nb.a(this, this.a), <b>2.0F</b>)` + `d(5)`（着火 5 秒）；
 *       现代 {@code SmallFireball.onHitEntity} 用 **5.0F** 且在 {@code hurtServer} 返回 false 时回滚着火 tick
 *       ⇒ 本 mixin 改 2.0F 并抑制回滚（R196 无条件点火）；</li>
 *   <li>方块命中：`rc.isNeighborAirBlock()` → `rc.setNeighborBlock(aqz.aw)`（邻块为空气则置火），**无 mob-griefing 门**；
 *       现代 {@code onHitBlock} 有 `!(owner instanceof Mob) || mobGriefing` 门 ⇒ 本 mixin 在 HEAD 接管为 R196 行为
 *       （并取消现代 `super.onHitBlock` 的 `state.onProjectileHit`）。</li>
 * </ul>
 *
 * <p><b>登记（适配，最小续接点）**：① 伤害来源现代用 `fireball(this, owner)`（R196 `nb.a(this, owner)`）；② 取消
 * `super.onHitBlock` 连带跳过 `state.onProjectileHit`（R196 `uo` 方块分支无 `block.a(...)`）与 `GameEvent`；
 * ③ `uo.L()=false`、`uo.attackEntityFrom→null`（免疫）现代已等价（{@code AbstractHurtingProjectile.hurtServer→false}）。
 */
@Mixin(SmallFireball.class)
public abstract class R196SmallFireballFlightMixin implements MiteR196Projectile {
	@Override
	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_PIERCING_PROJECTILE;
	}

	/** A-406, R196 uo.java:18-28: damage happens before d(5), so death drops see an unignited target. */
	@Redirect(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;igniteForSeconds(F)V"))
	private void mite$legacyDamageBeforeIgnite(Entity entity, float seconds) {
	}

	/** R196 {@code uo:21}：实体伤害 2.0F（现代 5.0F）。 */
	@Redirect(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mite$r196SmallFireballDamage(Entity entity, ServerLevel level, DamageSource source, float amount) {
		boolean damaged = entity.hurtServer(level, source, 2.0F);
		entity.igniteForSeconds(5.0F);
		return damaged;
	}

	/** R196 {@code uo:22}：`d(5)` 无条件点火（现代在伤害失败时回滚着火 tick）⇒ 置空回滚。 */
	@Redirect(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;setRemainingFireTicks(I)V"))
	private void mite$r196KeepIgnition(Entity entity, int remainingTicks) {
	}

	/** R196 {@code uo:23-24}：邻块为空气则置火（无 mob-griefing 门）。 */
	@Inject(method = "onHitBlock", at = @At("HEAD"), cancellable = true)
	private void mite$r196SmallFireballBlock(BlockHitResult hitResult, CallbackInfo ci) {
		SmallFireball self = (SmallFireball) (Object) this;

		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		BlockPos neighbor = hitResult.getBlockPos().relative(hitResult.getDirection());

		if (level.isEmptyBlock(neighbor)) {
			// A-407, R196 uo.java:23-24: always aqz.aw (ordinary fire). BaseFireBlock.getState
			// selects the physically removed soul fire on soul sand, which the chunk then
			// replaces with air.
			level.setBlockAndUpdate(neighbor, net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState());
		}

		ci.cancel();
	}
}
