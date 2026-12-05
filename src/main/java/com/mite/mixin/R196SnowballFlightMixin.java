package com.mite.mixin;

import com.mite.content.MiteR196Projectile;
import com.mite.content.MiteRaycastPolicies;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40：R196 雪球飞行 + 命中（canonical {@code up extends uq}）。
 *
 * <p><b>飞行</b>：共用 {@code uq.l_():152-176}（策略 {@code setForBluntProjectile}）⇒ 本 mixin 把
 * {@code Snowball} 标记为实现 {@link MiteR196Projectile}，由 {@code R196ThrowableFlightMixin} 改用 R196 射线 +
 * R196 阻力/重力次序。**命中效果仍交回现代**（{@link MiteR196Projectile#mite$onImpact} 默认 {@code false}）⇒
 * 既有 {@code R196SnowballDamageMixin}（{@code up.onImpact:16-38} 的伤害/淬火/岩浆元素转正常）继续生效。
 *
 * <p><b>方块分支（{@code up.onImpact:42-48}）</b>：R196 命中方块且**邻块为火**时
 * `world.douseFire(neighbor_x,y,z, this)`（{@code smoke_and_steam} 方块 FX + 熄灭 + 淬火），随后
 * `rc.getBlockHit().a(world,x,y,z,this)`（现代 {@code onHitBlock → state.onProjectileHit} 已覆盖）。
 *
 * <p><b>登记（适配，最小续接点）**：① {@code smoke_and_steam} 方块 FX 以 `LARGE_SMOKE` 粒子 +
 * `FIRE_EXTINGUISH` 音效近似（R196 为 `bcw.handleBlockFX(smoke_and_steam)` 的固定粒子/`random.fizz`）；
 * ② `causeQuenchEffect()`（对雪球自身的淬火特效）未建模；③ {@code up:51-53} 的 8×`snowballpoof` 由现代
 * {@code Snowball.onHit → broadcastEntityEvent(3)} 表达。
 */
@Mixin(Snowball.class)
public abstract class R196SnowballFlightMixin implements MiteR196Projectile {
	@Override
	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_BLUNT_PROJECTILE;
	}

	/** R196 {@code up.onImpact:43-45}：命中方块且**邻块为火**时熄灭之（`world.douseFire`）。 */
	@Inject(method = "onHit", at = @At("HEAD"))
	private void mite$r196DouseFire(HitResult result, CallbackInfo ci) {
		if (!(result instanceof BlockHitResult blockHit)) {
			return;
		}

		Snowball self = (Snowball) (Object) this;

		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		BlockPos neighbor = blockHit.getBlockPos().relative(blockHit.getDirection());

		if (!level.getBlockState(neighbor).is(Blocks.FIRE)) {
			return;
		}

		// abw.douseFire:5954-5964：smoke_and_steam 方块 FX → 静默置空 → 对灭火实体 causeQuenchEffect。
		// 第45批：与碗/瓶/桶共用唯一实现（MiteAncientMetalBucket.douseFire），不再另走 W10 雪球专用包。
		com.mite.content.MiteAncientMetalBucket.douseFire(level, neighbor, self);
	}
}
