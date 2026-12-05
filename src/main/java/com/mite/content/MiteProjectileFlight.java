package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * R196 {@code uq.EntityThrowable.l_():152-176} 投掷物飞行的端口核心——工单 #40。
 *
 * <pre>
 * current = getVec3(u,v,w); future = getVec3(u+x, v+y, w+z);
 * raycast = (this instanceof EntityWeb ? setForThrownWeb : setForBluntProjectile)(this).performVsBlocks();
 * if (blockCollision != null) raycast.setLimitToBlockCollisionPoint();
 * if (onServer() && raycast.performVsEntities().hasEntityCollisions()) c = raycast.getNearestCollision();
 * if (c != null) { 传送门方块 → setInPortal(...) ; 否则 onImpact(c) }
 * u+=x; v+=y; w+=z; 朝向插值; 阻力 x/y/z*=0.99（水中 0.8 + 水泡）; y-=0.03; setPosition(u,v,w);
 * </pre>
 *
 * <p><b>端口接线</b>：{@code R196ThrowableFlightMixin} 在现代 {@code ThrowableProjectile.tick} 上
 * ①把 {@code applyGravity}/{@code applyInertia} 对 R196 投掷物置空（延后到 tick 末，复刻 R196「先位移后阻力/重力」次序）；
 * ②把 {@code getHitResultOnMoveVector} 换成 {@link #raycastImpact}：投掷物自行处理命中者（{@code MiteThrownWeb}）
 * 返回 MISS（现代以「当前位置 + 全动量」位移，与 R196 {@code u+=x} 一致）；未自行处理者把 R196 命中转成现代
 * {@code HitResult} 交回（保留既有 {@code onHit*}/mixin，如雪球伤害）；
 * ③在 TAIL 调 {@link #applyInertiaAndGravity}。
 *
 * <p><b>水的判定</b>：canonical {@code abw:2938-2941}/{@code nn:1364-1370} 的 A 槽按**材质 == 水**判（waterlogged 方块不算水），
 * 不是现代 {@code Entity.isInWater()} 的水位口径，故三处一律走
 * {@link MiteWetTicks#isInWaterMaterial(net.minecraft.world.entity.Entity)}。
 *
 * <p><b>登记（适配，最小续接点）</b>：
 * <ul>
 *   <li>实体命中仅在服务端（canonical {@code onServer()}）；端口方块命中在客户端不回退（R196 客户端亦跑方块射线）——
 *       客户端仅差 1 tick 的本地预测，由服务端移除同步；</li>
 *   <li>传送门分支（canonical {@code uq:171-172 setInPortal(aqz.bj.getDestinationDimensionID(...))}）沿用端口既有
 *       {@link MitePortalBlock#entityInside} 的通用 {@code setAsInsidePortal}（前窗判为等价）⇒ 命中传送门方块时**不**走
 *       {@code onImpact}，交由现代传送门机制；</li>
 *   <li>策略 11/15（{@code TERMINATE_*_PERCENT}）的发起实体 RNG 分支（{@code raycast_seed_offset}+{@code k} 与
 *       {@code RNG.chance_in_10/4/2} 表）已接（{@link #r196TerminateChance}，见工单 #40 统筹验收 #4）；</li>
 *   <li>发射者 5 tick 排除以 {@code tickCount < 5} 表达 canonical {@code uq.j < 5}（{@code j} 与 {@code tickCount} 起点差见登记）。</li>
 * </ul>
 */
public final class MiteProjectileFlight {
	private MiteProjectileFlight() {
	}

	/**
	 * canonical 各类 {@code cannotRaycastCollideWith} 对「候选者 == 发射者」的匹配方式：
	 * <ul>
	 *   <li>{@link #EQ}：{@code uq:118}（{@code entity == this.h()}）/ {@code uh:235}（{@code entity == this.c}）——**纯引用相等**；</li>
	 *   <li>{@link #H}：{@code uj:97}（{@code entity.h(this.a)}）——取**候选者自身**的 {@code h(owner)}
	 *       （基类 {@code nn:2342-2344} = 引用相等，{@code si:36-38} 龙部件覆写 ⇒ 等于本体或其所属主体）。</li>
	 * </ul>
	 */
	public enum OwnerMatch {
		EQ,
		H
	}

	/**
	 * canonical {@code uq.l_():152-176} / {@code uj.l_():126-142}：一次性射线命中判定。
	 *
	 * @param ownerExclusionTicks canonical 排除发射者的 tick 门：{@code uq.j < 5} → 5；{@code uj.au < 25} → 25。
	 * @param ownerMatch canonical 候选者-发射者匹配方式：{@code uq}/{@code uh} = {@link OwnerMatch#EQ}；
	 *                   {@code uj} = {@link OwnerMatch#H}。
	 * @return 命中的最近碰撞（方块或实体）；{@code null} = 无命中，或命中端口等价覆盖的传送门方块
	 *         （canonical {@code setInPortal} 由现代传送门机制覆盖，不走 {@code onImpact}）。
	 */
	public static MiteRaycastCollision raycastImpact(Entity self, MiteR196Projectile projectile,
			int ownerExclusionTicks) {
		return raycastImpact(self, projectile, ownerExclusionTicks, OwnerMatch.EQ);
	}

	/** 同上，显式指定 {@code cannotRaycastCollideWith} 的候选者-发射者匹配方式（见 {@link OwnerMatch}）。 */
	public static MiteRaycastCollision raycastImpact(Entity self, MiteR196Projectile projectile,
			int ownerExclusionTicks, OwnerMatch ownerMatch) {
		net.minecraft.world.level.Level level = self.level();
		Vec3 origin = self.position();
		Vec3 limit = origin.add(self.getDeltaMovement());
		MiteRaycastPolicies policies = projectile.mite$r196ProjectilePolicies();

		// canonical uq:161-176 / uj:131-142：方块命中**两端都取**（`onServer()` 只门控实体段）。
		MiteRaycastCollision block = mite$withEntryFace(origin,
				MiteRaycast.performVsBlocks(level, origin, limit, policies, r196TerminateChance(self)));

		if (!(level instanceof ServerLevel serverLevel)) {
			return mite$portalOrImpact(self, block); // 客户端仅方块段。
		}

		// canonical uq:163 / uj:133 setLimitToBlockCollisionPoint()。
		Vec3 entityLimit = block != null ? block.positionHit() : limit;

		// canonical uq:166-168 / uj:136-138 performVsEntities().hasEntityCollisions() → getNearestCollision()。
		MiteRaycastCollision nearest = block;
		MiteRaycastCollision entityHit = MiteRaycast.nearestEntityCollision(serverLevel, self, origin, entityLimit,
				policies, entity -> mite$canRaycastCollideWith(self, entity, ownerExclusionTicks, ownerMatch));

		if (entityHit != null) {
			nearest = MiteRaycast.nearestCollision(serverLevel, self, origin, entityLimit, block, entityHit);
		}

		return mite$portalOrImpact(self, nearest);
	}

	private static MiteRaycastCollision mite$portalOrImpact(Entity self, MiteRaycastCollision collision) {
		if (collision == null || collision.blockHit() == null) return collision;
		net.minecraft.world.level.block.state.BlockState state = self.level().getBlockState(collision.blockHit());
		if (state.getBlock() instanceof MitePortalBlock portal) {
			// uq:170-175 calls nn.setInPortal at ray time; the earlier parent tick cannot consume this new flag.
			// Runegate/spawn-specific routing remains owned by the block carrier, outside this ordinary-door path.
			if (self instanceof ThrowableProjectile
					&& state.getValue(MitePortalBlock.DESTINATION) < MitePortalContract.RUNEGATE_BIT) {
				if (self.isOnPortalCooldown()) {
					self.setPortalCooldown(MitePortalContract.portalCooldown(self));
				} else {
					MitePortalEntityContract.recordEntry(self, portal);
					self.setAsInsidePortal(portal, collision.blockHit());
				}
			}
			return null;
		}
		return collision;
	}

	/**
	 * canonical {@code uq.cannotRaycastCollideWith:117-119}（{@code entity == h() && j < 5}）/
	 * {@code uj:96-98}（{@code entity.h(this.a) && au < 25}）/ {@code uh:234-236}（{@code entity == c && au < 5}），
	 * 叠加基类 {@code nn.cannotRaycastCollideWith:2984-2986}（{@code entity == this} ⇒ 恒排除）。
	 * <p>{@code nn.h(nn)}（{@code nn:2342-2344}）= {@code this == par1Entity}；**仅** {@code si:36-38}（龙部件）覆写为
	 * 「等于本体或其所属主体」⇒ 按 {@link #r196EntityH} 复刻（仅 {@link OwnerMatch#H} 路径使用）。
	 */
	private static boolean mite$canRaycastCollideWith(Entity self, Entity entity, int ownerExclusionTicks,
			OwnerMatch ownerMatch) {
		if (entity == self) {
			return false;   // nn:2984-2986
		}

		Entity owner = self instanceof net.minecraft.world.entity.projectile.Projectile projectile
				? projectile.getOwner()
				: null;

		if (owner == null || self.tickCount >= ownerExclusionTicks) {
			return true;
		}

		// uq:118 / uh:235 用纯引用相等；uj:97 用候选者自身的 `h(owner)`。
		return !(ownerMatch == OwnerMatch.H ? r196EntityH(entity, owner) : entity == owner);
	}

	/** canonical {@code nn.h(nn)}（{@code nn:2342-2344}）+ {@code si.h(nn)}（{@code si:36-38}）覆写。 */
	private static boolean r196EntityH(Entity entity, Entity other) {
		return entity == other
				|| (entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragonPart part
						&& part.parentMob == other);
	}

	/**
	 * 补出 canonical {@code RaycastCollision} 的命中面与邻块（{@code EntityWeb.onImpact} 的
	 * {@code getNeighborOfBlockHit()} / {@code neighbor_block_*} 依赖它）。
	 *
	 * <p>R196 由 DDA 推进轴/方块级 intercept 决定 {@code face_hit}；端口 {@code MiteRaycast.tryBlock} 只取
	 * {@code getCollisionShape().clip()} 的位置、未回填面 ⇒ 此处按「命中点落在哪个边界面 + 射线方向」推断
	 * 入口面，再用 {@code RaycastCollision} 的面→邻块规则（BOTTOM→y-1、TOP→y+1、NORTH→z-1、SOUTH→z+1、
	 * WEST→x-1、EAST→x+1）补出邻块。**登记（近似）**：极少数边/角命中多个候选面时取 |方向分量| 最大者。
	 */
	private static MiteRaycastCollision mite$withEntryFace(Vec3 origin, MiteRaycastCollision rc) {
		if (rc == null || rc.blockHit() == null || rc.neighbor() != null) {
			return rc;
		}

		Vec3 dir = rc.positionHit().subtract(origin);
		Vec3 offset = rc.positionHit().subtract(Vec3.atLowerCornerOf(rc.blockHit()));
		double[] d = {dir.x, dir.y, dir.z};
		double[] o = {offset.x, offset.y, offset.z};
		Direction[] negativeFace = {Direction.WEST, Direction.DOWN, Direction.NORTH};
		Direction[] positiveFace = {Direction.EAST, Direction.UP, Direction.SOUTH};
		Direction face = null;
		double best = -1.0;

		for (int axis = 0; axis < 3; axis++) {
			if (d[axis] > 1.0E-9 && o[axis] <= 1.0E-4) {
				if (Math.abs(d[axis]) > best) {
					best = Math.abs(d[axis]);
					face = negativeFace[axis];
				}
			} else if (d[axis] < -1.0E-9 && o[axis] >= 1.0 - 1.0E-4) {
				if (Math.abs(d[axis]) > best) {
					best = Math.abs(d[axis]);
					face = positiveFace[axis];
				}
			}
		}

		if (face == null) {
			return rc;
		}

		return new MiteRaycastCollision(rc.blockHit(), rc.offsetX(), rc.offsetY(), rc.offsetZ(), rc.metadata(),
				rc.blockHit().relative(face), face, rc.positionHit(), null);
	}

	/**
	 * canonical {@code uq.l_():203-217}：{@code var18 = 0.99}（{@code H()} 水中 0.8 + 4 个水泡粒子），
	 * {@code x/y/z *= var18; y -= e()}（逐类重力，见 {@link MiteR196Projectile#mite$r196Gravity}）。
	 */
	public static void applyInertiaAndGravity(ThrowableProjectile self, MiteR196Projectile projectile,
			boolean waterBeforeMovement) {
		Vec3 movement = self.getDeltaMovement();
		Vec3 position = self.position();
		float inertia;

		if (waterBeforeMovement) {
			for (int i = 0; i < 4; i++) {
				self.level().addParticle(ParticleTypes.BUBBLE, position.x - movement.x * 0.25,
						position.y - movement.y * 0.25, position.z - movement.z * 0.25, movement.x, movement.y,
						movement.z);
			}

			inertia = 0.8F;
		} else {
			inertia = 0.99F;
		}

		Vec3 scaled = movement.scale((double) inertia);
		self.setDeltaMovement(scaled.x, scaled.y - (double) projectile.mite$r196Gravity(), scaled.z);
	}

	/**
	 * canonical {@code uj.l_():169-184}：{@code var17 = c() = 0.95}（{@code H()} 水中 0.8 + 4 水泡），
	 * 先沿**存储加速度** {@code (b,c,d)}（{@code uj:35-38/53-55}，见
	 * {@link MiteR196Projectile#mite$r196Acceleration}）加速、再 {@code *= var17}。
	 * 无存储加速度时回退现代「沿当前方向 {@code accelerationPower}」表达（登记）。
	 */
	public static void applyHurtingInertia(AbstractHurtingProjectile self, MiteR196Projectile projectile) {
		Vec3 movement = self.getDeltaMovement();
		Vec3 position = self.position();
		float inertia;

		if (MiteWetTicks.isInWaterMaterial(self)) {
			for (int i = 0; i < 4; i++) {
				self.level().addParticle(ParticleTypes.BUBBLE, position.x - movement.x * 0.25,
						position.y - movement.y * 0.25, position.z - movement.z * 0.25, movement.x, movement.y,
						movement.z);
			}

			inertia = 0.8F;
		} else {
			// uv.c(): dangerous skull overrides uj's air inertia only.
			inertia = self instanceof net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull skull
					&& skull.isDangerous() ? 0.73F : 0.95F;
		}

		Vec3 stored = projectile.mite$r196Acceleration();
		Vec3 accel = stored != null ? stored
				: (movement.lengthSqr() > 1.0E-12 ? movement.normalize().scale(self.accelerationPower) : Vec3.ZERO);
		self.setDeltaMovement(movement.add(accel).scale((double) inertia));
	}

	/** 现代 MISS（{@code getType()==MISS}）结果：位置取「当前位置 + 全动量」，用于投掷物自行处理命中后不回退。 */
	public static HitResult missHitResult(Entity self) {
		Vec3 end = self.position().add(self.getDeltaMovement());
		return BlockHitResult.miss(end, Direction.UP, BlockPos.containing(end));
	}

	/**
	 * canonical 射线**方块部分**（含命中面/邻块补全），供箭（{@code uh}）的 block clip 替换用。
	 * R196 方块段**两端都跑**（{@code uh:307} 无 {@code onServer()} 门）⇒ 端口亦按任意 {@code Level} 执行。
	 */
	public static MiteRaycastCollision raycastBlocks(Entity self, MiteR196Projectile projectile) {
		Vec3 origin = self.position();
		Vec3 limit = origin.add(self.getDeltaMovement());
		MiteRaycastCollision block = MiteRaycast.performVsBlocks(self.level(), origin, limit,
				projectile.mite$r196ProjectilePolicies(), r196TerminateChance(self));
		return mite$withEntryFace(origin, block);
	}

	/**
	 * canonical {@code Raycast.isFullyImpeded:198-218} 的 policy 11/15（{@code TERMINATE_*_PERCENT}）随机终止——
	 * {@code originator == null ? false : RNG.chance_in_10[++originator.raycast_seed_offset + originator.k & 32767]
	 * && RNG.chance_in_4[++… & 32767]}（policy 15 用 {@code chance_in_2} 起，{@code &&} 短路 ⇒ 首个 false 只消费 1 次）。
	 *
	 * <p>{@code originator.k} = R196 实体 id（{@code nn:8/97}）⇒ 端口 {@code entity.getId()}；
	 * {@code raycast_seed_offset} 见 {@link MiteRaycastSeedOffsetHolder}；表取自 {@link MiteRngTables}（按世界种子）。
	 *
	 * @return {@code null} = 无发起实体（canonical 该分支恒 false）。
	 */
	public static java.util.function.IntPredicate r196TerminateChance(Entity originator) {
		if (originator == null || !(originator instanceof MiteRaycastSeedOffsetHolder)) {
			return null;
		}

		// canonical RNG 表是「每个世界构造期按存档种子初始化」的全局表（abw:181 客户端 / :266 服务端）：
		// 单机客户端与集成服务器**同表同游标**，故客户端也必须走表而不是直接返回 null（SF-0077）。
		// 多人专用服拿不到世界种子 ⇒ 退化为「无发起实体」分支（登记：差异仅是不推进表索引）。
		long worldSeed;

		if (originator.level() instanceof ServerLevel serverLevel) {
			worldSeed = serverLevel.getSeed();
		} else {
			worldSeed = MiteClientWorldSeed.current();

			if (worldSeed == MiteClientWorldSeed.NO_SEED) {
				return null;
			}
		}

		MiteRngTables tables = MiteRngTables.shared(worldSeed);
		MiteRaycastSeedOffsetHolder holder = (MiteRaycastSeedOffsetHolder) originator;
		int id = originator.getId();

		return policy -> {
			if (policy == MiteRaycastPolicies.TERMINATE_10_PERCENT) {
				if (!tables.chanceIn10[(holder.mite$incrementRaycastSeedOffset() + id) & MiteRngTables.SIZE - 1]) {
					return false;
				}

				return tables.chanceIn4[(holder.mite$incrementRaycastSeedOffset() + id) & MiteRngTables.SIZE - 1];
			}

			if (policy == MiteRaycastPolicies.TERMINATE_50_PERCENT) {
				if (!tables.chanceIn2[(holder.mite$incrementRaycastSeedOffset() + id) & MiteRngTables.SIZE - 1]) {
					return false;
				}

				return tables.chanceIn4[(holder.mite$incrementRaycastSeedOffset() + id) & MiteRngTables.SIZE - 1];
			}

			return false;
		};
	}

	/** R196 {@code RaycastCollision} → 现代 {@code HitResult}（交回现代命中路径时用）。 */
	public static HitResult toHitResult(MiteRaycastCollision collision) {
		if (collision.entityHit() != null) {
			return new EntityHitResult(collision.entityHit(), collision.positionHit());
		}

		Direction face = collision.faceHit() == null ? Direction.UP : collision.faceHit();
		return new BlockHitResult(collision.positionHit(), face, collision.blockHit(), false);
	}

	/**
	 * R196 {@code nn.isSuspendedInLiquid():2688-2693}.
	 *
	 * <p>The canonical method first rejects a vehicle and on-ground entity, then
	 * checks water/lava. Its {@code getBlockRestingOn(0.2F)} implementation
	 * delegates to a routine guarded by {@code onGround && vehicle == null};
	 * because this call is reached only when {@code !onGround}, that support
	 * query is canonically always null. Do not replace it with modern
	 * {@code getOnPos()} or collision probing: those would add a non-canonical
	 * support gate.</p>
	 */
	private static boolean r196IsSuspendedInLiquid(Entity entity) {
		return !entity.isPassenger() && !entity.onGround()
				&& (MiteWetTicks.isInWaterMaterial(entity) || entity.isInLava());
	}

	/**
	 * canonical {@code uq.uq(world, owner):43-59}：发射散布系数 {@code wander}——玩家按经验等级
	 * （{@code level < 0 ? 5.0F + level*(-0.5F) : 0.5F + 4.5F / Math.pow(0.8F + (level+1)/5.0F, 2.0)}）；
	 * 非玩家 {@code 1.0F}；{@code isSuspendedInLiquid()} 时 {@code ×2.0F}。
	 */
	public static float r196ThrowerWander(Entity thrower) {
		float wander;

		if (thrower instanceof net.minecraft.world.entity.player.Player player) {
			int level = player.experienceLevel;
			wander = level < 0 ? 5.0F + level * -0.5F
					: (float) (0.5 + 4.5 / Math.pow(0.8F + (level + 1) / 5.0F, 2.0));
		} else {
			wander = 1.0F;
		}

		if (r196IsSuspendedInLiquid(thrower)) {
			wander *= 2.0F;
		}

		return wander;
	}

	/**
	 * R196 **弓箭**散布（{@code uh:121-139}，玩家手持弓；与 {@link #r196ThrowerWander} 的 {@code uq} 式不同——
	 * 多出 ARCHERY 技能门与 {@code true_flight} 加成）：
	 * <pre>
	 * int effective = player.getExperienceLevel();
	 * if (effective >= 0 && world.areSkillsEnabled() && !player.hasSkill(ARCHERY)) effective = 0;
	 * effective += aaw.getEnchantmentLevelFractionOfInteger(true_flight, launcher, 40);   // = round(40 × level/5) = 8×level
	 * wander = effective < 0 ? 5.0F + effective*-0.5F : 0.5F + 4.5F / pow(0.8F + (effective+1)/5.0F, 2.0);
	 * if (player.isSuspendedInLiquid()) wander *= 2.0F;
	 * </pre>
	 * 现代 {@code BowItem.releaseUsing} 的 uncertainty 常量为 {@code 1.0F} → 由本值替换
	 * （见 {@link com.mite.mixin.R196ArrowWanderMixin}）。
	 */
	public static float r196ArrowWander(net.minecraft.world.entity.player.Player player,
			net.minecraft.world.item.ItemStack launcher) {
		int effective = com.mite.content.MiteLevel.experienceLevel(player);

		if (effective >= 0 && player.level() instanceof net.minecraft.server.level.ServerLevel server
				&& com.mite.content.MiteSkillSettings.of(server).skillsEnabled()
				&& player instanceof com.mite.player.MitePlayerData data
				&& !data.mite$hasSkill(com.mite.content.MiteSkill.ARCHERY)) {
			effective = 0;
		}

		effective += com.mite.content.MiteEnchantments.levelFractionOfInteger(launcher, "mite:true_flight", 5, 40);

		float wander = effective < 0
				? 5.0F + effective * -0.5F
				: (float) (0.5 + 4.5 / Math.pow(0.8F + (effective + 1) / 5.0F, 2.0));

		if (r196IsSuspendedInLiquid(player)) {
			wander *= 2.0F; // canonical isSuspendedInLiquid()
		}

		return wander;
	}

	/**
	 * canonical {@code uq.c(double,double,double,float,float):84-102}：先归一化方向，再逐轴
	 * {@code += nextGaussian()*0.0075F*wander}（**恒消费 3 次高斯**，wander=0 也消费），再 {@code ×speed}；
	 * 同时按 {@code uq:99-100} 设置 yaw/pitch（{@code atan2(x,z)} / {@code atan2(y,horiz)}）。
	 */
	/** uh.c():172-181: float sqrt, then per-axis Gaussian/Boolean in exact order. */
	public static Vec3 r196ArrowMovement(Entity arrow, double x, double y, double z, float speed, float wander) {
		float length = (float) Math.sqrt(x * x + y * y + z * z);
		x /= length;
		y /= length;
		z /= length;
		var random = arrow.getRandom();
		x += random.nextGaussian() * (random.nextBoolean() ? -1 : 1) * 0.0075F * wander;
		y += random.nextGaussian() * (random.nextBoolean() ? -1 : 1) * 0.0075F * wander;
		z += random.nextGaussian() * (random.nextBoolean() ? -1 : 1) * 0.0075F * wander;
		return new Vec3(x * speed, y * speed, z * speed);
	}

	public static void r196Launch(Entity projectile, Vec3 direction, float speed, float wander) {
		// uq:85-94: float sqrt is promoted for division; 0.0075F is not a double literal.
		float length = (float) Math.sqrt(direction.x * direction.x + direction.y * direction.y + direction.z * direction.z);
		net.minecraft.util.RandomSource random = projectile.getRandom();
		double x = direction.x / length + random.nextGaussian() * 0.0075F * wander;
		double y = direction.y / length + random.nextGaussian() * 0.0075F * wander;
		double z = direction.z / length + random.nextGaussian() * 0.0075F * wander;
		Vec3 velocity = new Vec3(x * (double) speed, y * (double) speed, z * (double) speed);

		projectile.setDeltaMovement(velocity);

		float horizontal = (float) Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
		projectile.setYRot((float) (Math.atan2(velocity.x, velocity.z) * 180.0 / Math.PI));
		projectile.setXRot((float) (Math.atan2(velocity.y, horizontal) * 180.0 / Math.PI));
		projectile.yRotO = projectile.getYRot();
		projectile.xRotO = projectile.getXRot();
	}
}
