package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * MITE 投掷凝胶球（canonical {@code EntityGelatinousSphere extends uq}）——工单 #40 §C。
 *
 * <ul>
 *   <li>{@code e()} 与 {@code EntityBrick} 同为 **0.07F**；{@code uq.c()} 特判 ⇒ 发射速度 **1.2F**（由发射处 {@code pow} 传入）；</li>
 *   <li>{@code onImpact:29-86}：实体 `attackEntityFrom(nb.a(this,h()), 1.0F + item.getAttackDamage(subtype))`，被负面影响则
 *       `entityFX(steam_with_hiss)`；服务端方块分支按 {@code hasPepsin()}/{@code isAcidic()} 对**邻块（face 反向）**与
 *       **命中块**调 `onContactWithPepsin`/`onContactWithAcid`，随后 `rc.getBlockHit().a(...)`；8× 粒子随 subtype；
 *       服务端消失。</li>
 * </ul>
 *
 * <p><b>登记（适配，最小续接点）**：① R196 逐 subtype 粒子 **非自定义粒子**——canonical {@code bfl:2402-2411}
 * = {@code new bdo(world, x, y, z, yc.aO)} / {@code (…, yc.aO, 1..4)}（`bdo` = 物品碎裂粒子，取该 subtype 图标）
 * ⇒ 端口 `ParticleTypes.ITEM` + 本球物品栈 **精确等价**（8 次×1 粒、零初速）；② `steam_with_hiss` 以 `CLOUD`×10 近似；
 * ③ R196 方块分支在接触后**重新取块**再 `block.a(...)`，端口以原命中块 `onProjectileHit` 近似；④ 子类型以 5 个独立物品表达
 * （见 {@link MiteGelatinousSpheres}）。
 */
public class MiteThrownGelatinousSphere extends ThrowableItemProjectile implements MiteR196Projectile {
	public MiteThrownGelatinousSphere(EntityType<? extends MiteThrownGelatinousSphere> type, Level level) {
		super(type, level);
	}

	public MiteThrownGelatinousSphere(Level level, LivingEntity owner, ItemStack itemStack) {
		super(MiteEntities.THROWN_GELATINOUS_SPHERE, owner, level, itemStack);
	}

	@Override
	protected Item getDefaultItem() {
		return MiteGelatinousSpheres.ITEMS.isEmpty() ? net.minecraft.world.item.Items.SLIME_BALL
				: MiteGelatinousSpheres.ITEMS.get(0);
	}

	/** canonical nt:149-237 has no sphere entry; nn:1759-1783 therefore refuses normal/chunk saves. */
	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean saveAsPassenger(net.minecraft.world.level.storage.ValueOutput output) {
		return false;
	}

	@Override
	public MiteRaycastPolicies mite$r196ProjectilePolicies() {
		return MiteRaycastPolicies.FOR_BLUNT_PROJECTILE;
	}

	/** R196 {@code EntityGelatinousSphere.e()}：重力 0.07F（与 {@code EntityBrick} 同）。 */
	@Override
	public float mite$r196Gravity() {
		return 0.07F;
	}

	/** canonical {@code EntityGelatinousSphere.onImpact:29-86}。 */
	@Override
	public boolean mite$onImpact(MiteRaycastCollision rc) {
		int subtype = MiteGelatinousSpheres.subtypeOf(this.getItem().getItem());

		if (subtype < 0) {
			subtype = 0;
		}

		if (!(this.level() instanceof ServerLevel level)) {
			return true;
		}

		if (rc.isEntity()) {
			// canonical EntityGelatinousSphere:31 has no LivingEntity gate.
			net.minecraft.world.entity.Entity victim = rc.entityHit();
			// A-299: nn.isImmuneTo:1647-1652 for non-living victims — nn.isHarmedByPepsin false /
			// isHarmedByAcid true (nn:1350-1355); ss (EntityItem) delegates to ye:1288-1293.
			if (!(victim instanceof LivingEntity) && !victim.isInvulnerable()) {
				boolean pepsin = MiteGelatinousSpheres.hasPepsin(subtype);
				boolean harmed = victim instanceof net.minecraft.world.entity.item.ItemEntity item
						? MiteItemDissolve.isHarmedBy(item.getItem(), !pepsin)
						: !pepsin;
				if (!harmed) {
					return true;
				}
			}
			boolean affected = victim.hurtServer(level,
					this.damageSources().thrown(this, this.getOwner()),
					1.0F + (float) MiteGelatinousSpheres.attackDamage(subtype));

			if (affected) {
				mite$steamWithHissFX(level, victim);   // canonical bcw:1779-1781
			}
		} else if (rc.blockHit() != null) {
			BlockPos hit = rc.blockHit();
			Direction face = rc.faceHit() == null ? Direction.UP : rc.faceHit();

			if (MiteGelatinousSpheres.hasPepsin(subtype)) {
				if (rc.neighbor() != null) {
					MiteBlockDissolve.onContactWithPepsin(level, rc.neighbor(), face.getOpposite(), true);
				}

				MiteBlockDissolve.onContactWithPepsin(level, hit, face, true);
			}

			if (MiteGelatinousSpheres.isAcidic(subtype)) {
				if (rc.neighbor() != null) {
					MiteBlockDissolve.onContactWithAcid(level, rc.neighbor(), face.getOpposite(), true);
				}

				MiteBlockDissolve.onContactWithAcid(level, hit, face, true);
			}

			BlockState state = level.getBlockState(hit);
			// A-283: EntityGelatinousSphere.java:37-69 only calls aqz.a(...) overrides; modern onProjectileHit
			// (bell/target/TNT/candle/campfire...) has no R196 counterpart, so it is not invoked.
			// canonical aqz.a(world,x,y,z,entity)（R196 投射物撞方块回调）：本投射物走自研 raycast，
			// 不经过 Projectile.onHitBlock，故在此显式补一次（与 R196ProjectileBlockCallbackMixin 互斥、不重复）。
			MiteR196ProjectileBlockCallbacks.onProjectileHit(level, hit, state, this);
		}

		ItemStack stack = this.getItem();
		ParticleOptions particle = stack.isEmpty() ? ParticleTypes.CRIT
				: new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack));

		for (int i = 0; i < 8; i++) {
			level.sendParticles(particle, this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		}

		this.discard();
		return true;
	}

	/**
	 * canonical {@code bcw.handleEntityFX:1779-1781}（{@code EnumEntityFX.steam_with_hiss}）：
	 * <pre>
	 * entity.spawnSteamParticles(entity.ae ? 10 : 5);                       // nn:718-720 → spawnParticles(explode, n, 0.02F)
	 * world.a(posX, foot_pos_y + entity.P / 2.0F, posZ, "random.fizz", 0.7F,
	 *         1.6F + (this.e.nextFloat() - this.e.nextFloat()) * 0.4F, false);
	 * </pre>
	 * {@code entity.ae} = 该实体**在水中**（{@code nn.I():1388-1405} 以材质 {@code akc.h} = 水写入）⇒ 端口 {@code isInWater()}；
	 * 粒子位置 = **脚底 + 身高**（{@code nn:714}；不可用中点）；音高用**世界随机 2 次**（{@code bcw.e}）。
	 *
	 * <p><b>登记（近似）</b>：① R196 的 {@code EnumParticle.explode} 现代精确对应未定（端口沿用 {@code CLOUD}，需游戏目视裁定）；
	 * ② {@code nn.spawnParticles} 的**逐颗高斯偏移 + 逐颗 {@code nextFloat}` 实体随机**改以现代 {@code sendParticles} 的
	 * 均匀散布表达（同 {@link MiteThrownWeb} 既有 FX 约定）；R196 该 FX 本在**客户端**执行 ⇒ 端口在服务端计算（RNG 源差异，登记）。
	 */
	private static void mite$steamWithHissFX(ServerLevel level, net.minecraft.world.entity.Entity victim) {
		MiteEntityFX.steamWithHiss(level, victim);   // canonical bcw:1779-1781（集中到 MiteEntityFX，逐值不变）
	}
}
