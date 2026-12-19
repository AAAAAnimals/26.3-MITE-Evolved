package com.mite.content;

import java.util.List;
import java.util.function.IntPredicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * R196 world 级方块射线遍历（canonical {@code abw.tryRaycastVsBlocks(Raycast):...}）——工单 #40 步骤 ③。
 *
 * <pre>
 * 起点方块先测；随后最多 200 步：按各轴下一个体素边界求参数 t，取最小轴推进到该边界，更新体素坐标（面决定 -1/+1），
 * 测新体素的方块：可射线碰撞（{@code aqz.a(metadata, hit_liquids)}，内部经 {@code ignoreBlock} 累计阻抗）且
 * {@code tryRaycastVsBlock} 命中 → 返回该命中；到 limit 体素/200 步/NaN → null。
 * </pre>
 *
 * <p><b>登记（近似）</b>：① {@code aqz.a(metadata, hit_liquids)}（逐方块可射线碰撞）以
 * {@code !isAir && (hitLiquids || 非液体)} + {@link MiteRaycastPolicies#ignoreBlock} 表达；
 * ② 方块拦截直接执行canonical六面闭区间求交，命中点和邻块从选中面导出。
 * 锅/漏斗/酿造台数组及仙人掌/雪层/灵魂沙state盒已显式恢复；其余方块仍取宿主碰撞形状，完整几何分派尚未全部移植。
 */
public final class MiteRaycast {
	private MiteRaycast() {
	}

	/** canonical {@code abw.tryRaycastVsBlocks}。 */
	public static MiteRaycastCollision tryRaycastVsBlocks(net.minecraft.world.level.Level level, Vec3 origin, Vec3 limit,
			MiteRaycastPolicies policies, IntPredicate terminateChance) {
		MiteRaycastImpedance impedance = new MiteRaycastImpedance();
		boolean hitLiquids = !policies.alwaysIgnoreLiquids();
		IntPredicate fullyImpeded = policy -> impedance.isFullyImpeded(policy, terminateChance);

		if (Double.isNaN(origin.x) || Double.isNaN(origin.y) || Double.isNaN(origin.z) || Double.isNaN(limit.x)
				|| Double.isNaN(limit.y) || Double.isNaN(limit.z)) {
			return null;
		}

		int limitX = Mth.floor(limit.x);
		int limitY = Mth.floor(limit.y);
		int limitZ = Mth.floor(limit.z);
		int x = Mth.floor(origin.x);
		int y = Mth.floor(origin.y);
		int z = Mth.floor(origin.z);

		MiteRaycastCollision first = tryBlock(level, x, y, z, origin, limit, policies, fullyImpeded, hitLiquids, origin);
		if (first != null) {
			return first;
		}

		Vec3 pos = origin;

		for (int step = 200; step >= 0; step--) {
			if (Double.isNaN(pos.x) || Double.isNaN(pos.y) || Double.isNaN(pos.z)) {
				return null;
			}

			if (x == limitX && y == limitY && z == limitZ) {
				return null;
			}

			boolean stepX = limitX != x;
			boolean stepY = limitY != y;
			boolean stepZ = limitZ != z;
			double boundaryX = limitX > x ? x + 1.0 : x;
			double boundaryY = limitY > y ? y + 1.0 : y;
			double boundaryZ = limitZ > z ? z + 1.0 : z;
			double dx = limit.x - pos.x;
			double dy = limit.y - pos.y;
			double dz = limit.z - pos.z;
			double tX = stepX ? (boundaryX - pos.x) / dx : Double.MAX_VALUE;
			double tY = stepY ? (boundaryY - pos.y) / dy : Double.MAX_VALUE;
			double tZ = stepZ ? (boundaryZ - pos.z) / dz : Double.MAX_VALUE;

			// SF-0076（canonical `abw.java:1774-1833` + `Raycast.java:198-218`）：跨过同界面后**三轴全部重新 floor**，
			// 且只对“所选负向面”做 -1 修正。端口原先只更新单一轴 ⇒ 同界步进会额外访问旁格（并消费该格策略的随机）。
			if (tX < tY && tX < tZ) {
				int previousX = x;
				pos = new Vec3(boundaryX, pos.y + dy * tX, pos.z + dz * tX);
				x = Mth.floor(pos.x) + (limitX < previousX ? -1 : 0);
				y = Mth.floor(pos.y);
				z = Mth.floor(pos.z);
			} else if (tY < tZ) {
				int previousY = y;
				pos = new Vec3(pos.x + dx * tY, boundaryY, pos.z + dz * tY);
				x = Mth.floor(pos.x);
				y = Mth.floor(pos.y) + (limitY < previousY ? -1 : 0);
				z = Mth.floor(pos.z);
			} else {
				int previousZ = z;
				pos = new Vec3(pos.x + dx * tZ, pos.y + dy * tZ, boundaryZ);
				x = Mth.floor(pos.x);
				y = Mth.floor(pos.y);
				z = Mth.floor(pos.z) + (limitZ < previousZ ? -1 : 0);
			}

			MiteRaycastCollision hit = tryBlock(level, x, y, z, pos, limit, policies, fullyImpeded, hitLiquids, origin);

			if (hit != null) {
				return hit;
			}
		}

		return null;
	}

	/**
	 * canonical {@code Raycast.performVsBlocks:234-264}：4 次微小偏移（origin ±1e-4 于 x/z）重试，取最近命中。
	 */
	public static MiteRaycastCollision performVsBlocks(net.minecraft.world.level.Level level, Vec3 origin, Vec3 limit,
			MiteRaycastPolicies policies, IntPredicate terminateChance) {
		MiteRaycastCollision[] results = new MiteRaycastCollision[4];
		results[0] = tryRaycastVsBlocks(level, new Vec3(origin.x - 1.0E-4, origin.y, origin.z), limit, policies,
				terminateChance);
		results[1] = tryRaycastVsBlocks(level, new Vec3(origin.x + 1.0E-4, origin.y, origin.z), limit, policies,
				terminateChance);
		results[2] = tryRaycastVsBlocks(level, new Vec3(origin.x, origin.y, origin.z - 1.0E-4), limit, policies,
				terminateChance);
		results[3] = tryRaycastVsBlocks(level, new Vec3(origin.x, origin.y, origin.z + 1.0E-4), limit, policies,
				terminateChance);

		MiteRaycastCollision nearest = null;
		double nearestDistance = 0.0;

		for (MiteRaycastCollision result : results) {
			if (result == null) {
				continue;
			}

			double distance = result.distanceFromOriginToCollisionPoint(origin);

			if (nearest == null || distance < nearestDistance) {
				nearest = result;
				nearestDistance = distance;
			}
		}

		return nearest;
	}

	/**
	 * 消费点便捷：玩家**方块选择**射线（canonical {@code Raycast(of observer, float partial_tick, double distance)}
	 * + {@code setOriginAndLimitForLookVector} + {@code setForSelection(hit_liquids)}）。
	 *
	 * <p><b>登记（适配）</b>：R196 起点 = 眼睛位置（`of` 的观察点）、终点 = 起点 + 视线 × 距离；
	 * 端口以 {@code observer.getEyePosition()}/{@code getViewVector()} 表达；partial_tick 以 1.0F（无插值）。
	 */
	public static MiteRaycastCollision forBlockSelection(net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity observer,
			double reach, boolean hitLiquids) {
		Vec3 origin = observer.getEyePosition();
		Vec3 limit = origin.add(observer.getViewVector(1.0F).scale(reach));
		MiteRaycastPolicies policies = hitLiquids ? MiteRaycastPolicies.FOR_SELECTION_HIT_LIQUIDS
				: MiteRaycastPolicies.FOR_SELECTION_IGNORE_LIQUIDS;

		return performVsBlocks(level, origin, limit, policies, null);
	}

	/**
	 * 同上，但**显式给定 origin/limit** —— 供客户端每帧选择射线使用（canonical {@code uf:2192-2206}
	 * `new Raycast(this, partial_tick, 16.0)` ⇒ 眼位按 {@code partial_tick} 插值、长度恒 **16.0**）。
	 *
	 * <p>canonical 主选择路径实参 `hit_liquids = false` 由三条独立路径互证：
	 * {@code bfe.a(float):220}（每帧悬停）/ {@code bfl.a(...):325}（高亮）/ {@code ka:873}（服务端权威校验）。
	 */
	public static MiteRaycastCollision forBlockSelection(net.minecraft.world.level.Level level, Vec3 origin, Vec3 limit,
			boolean hitLiquids) {
		MiteRaycastPolicies policies = hitLiquids ? MiteRaycastPolicies.FOR_SELECTION_HIT_LIQUIDS
				: MiteRaycastPolicies.FOR_SELECTION_IGNORE_LIQUIDS;

		return performVsBlocks(level, origin, limit, policies, null);
	}

	/**
	 * 消费点便捷：**物理伸手**射线（canonical {@code RaycastPolicies.for_physical_reach} +
	 * {@code Raycast.performVsBlocks}），供 `EntityAnimalWatcher.check_clipping` 等消费。
	 */
	public static MiteRaycastCollision forPhysicalReach(net.minecraft.world.level.Level level, Vec3 origin, Vec3 limit) {
		return performVsBlocks(level, origin, limit, MiteRaycastPolicies.FOR_PHYSICAL_REACH, null);
	}

	/** canonical {@code abw.getBlockCollisionForVision(atc origin, atc limit, boolean ignore_leaves)}。 */
	public static MiteRaycastCollision getBlockCollisionForVision(net.minecraft.world.level.Level level, Vec3 origin, Vec3 limit,
			boolean ignoreLeaves) {
		return performVsBlocks(level, origin, limit, MiteRaycastPolicies.forVision(ignoreLeaves), null);
	}

	/** canonical {@code abw.checkForLineOfSight(atc origin, atc limit, boolean ignore_leaves)}。 */
	public static boolean checkForLineOfSight(net.minecraft.world.level.Level level, Vec3 origin, Vec3 limit, boolean ignoreLeaves) {
		return getBlockCollisionForVision(level, origin, limit, ignoreLeaves) == null;
	}

	/**
	 * canonical {@code abw.getBlockCenterPos(int x, int y, int z)}：{@code (x + 0.50000001, y + 0.5F, z + 0.5F)}（保留 float 加法）。
	 */
	public static Vec3 getBlockCenterPos(int x, int y, int z) {
		return new Vec3((double) x + 0.50000001, (double) (y + 0.5F), (double) (z + 0.5F));
	}

	/**
	 * canonical {@code abw.canCastRayBetweenBlockCenters(policies, ox, oy, oz, tx, ty, tz, allow_collision_at_target_coords)}：
	 * 两端方块中心射线（policies）；命中为 null，或允许且命中恰在目标方块 → true。
	 */
	public static boolean canCastRayBetweenBlockCenters(net.minecraft.world.level.Level level, MiteRaycastPolicies policies, int originX,
			int originY, int originZ, int targetX, int targetY, int targetZ, boolean allowCollisionAtTargetCoords) {
		MiteRaycastCollision rc = performVsBlocks(level, getBlockCenterPos(originX, originY, originZ),
				getBlockCenterPos(targetX, targetY, targetZ), policies, null);

		return rc == null || allowCollisionAtTargetCoords && rc.isBlockAt(targetX, targetY, targetZ);
	}

	/** canonical {@code Raycast.getNearestEntityCollision()}（= 排序后 {@code entity_collisions.get(0)}）。 */
	public static MiteRaycastCollision nearestEntityCollision(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.Entity originator, Vec3 origin, Vec3 limit, MiteRaycastPolicies policies) {
		return nearestEntityCollision(level, originator, origin, limit, policies, entity -> true);
	}

	/**
	 * 同上，附加 R196 {@code originator.cannotRaycastCollideWith(entity)} 过滤（工单 #40 投掷物：R196
	 * {@code uq.cannotRaycastCollideWith:117-119} 在 {@code j < 5} 时排除发射者）。
	 */
	public static MiteRaycastCollision nearestEntityCollision(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.Entity originator, Vec3 origin, Vec3 limit, MiteRaycastPolicies policies,
			java.util.function.Predicate<net.minecraft.world.entity.Entity> canCollideWith) {
		java.util.List<MiteRaycastCollision> collisions = performVsEntities(level, originator, origin, limit, policies,
				canCollideWith);

		return collisions.isEmpty() ? null : collisions.get(0);
	}

	/**
	 * canonical {@code Raycast.getNearestCollision():472-490}（工单 #40 投掷物：R196 {@code uq:167}
	 * {@code var3 = raycast.getNearestCollision()} 的端口入口；方块/实体最近 + {@code calcEntityBiasMethod2} 偏置）。
	 */
	public static MiteRaycastCollision nearestCollision(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.Entity originator, Vec3 origin, Vec3 limit, MiteRaycastCollision blockCollision,
			MiteRaycastCollision nearestEntityCollision) {
		return getNearestCollision(level, originator, origin, limit, blockCollision, nearestEntityCollision);
	}

	/**
	 * canonical {@code ss.canRaycastToEntity(of entity_living)}：以物品中心为起点、`for_entity_item_pickup`，
	 * 对目标 0.25/0.5/0.75 三档高度各发一条 `checkForNoBlockCollision`。
	 */
	public static boolean canRaycastToEntity(net.minecraft.world.level.Level level, Vec3 origin, net.minecraft.world.entity.Entity entity) {
		return checkForNoBlockCollision(level, origin, footPosPlusFractionOfHeight(entity, 0.25F),
				MiteRaycastPolicies.FOR_ENTITY_ITEM_PICKUP)
				|| checkForNoBlockCollision(level, origin, footPosPlusFractionOfHeight(entity, 0.5F),
						MiteRaycastPolicies.FOR_ENTITY_ITEM_PICKUP)
				|| checkForNoBlockCollision(level, origin, footPosPlusFractionOfHeight(entity, 0.75F),
						MiteRaycastPolicies.FOR_ENTITY_ITEM_PICKUP);
	}

	/**
	 * canonical {@code oa.canRaycastToEntity(of elb):278-287}（经验球 {@code oa}）：以球心为起点、
	 * {@code for_physical_reach_narrow}，对目标 0.25/0.5/0.75 三档高度各发一条
	 * {@code checkForNoBlockCollision}（消 {@code js.tryCreateNewLivingEntityCloseTo} 无关）。
	 */
	public static boolean canRaycastToEntityNarrow(net.minecraft.world.level.Level level, Vec3 origin,
			net.minecraft.world.entity.Entity entity) {
		return checkForNoBlockCollision(level, origin, footPosPlusFractionOfHeight(entity, 0.25F),
				MiteRaycastPolicies.FOR_PHYSICAL_REACH_NARROW)
				|| checkForNoBlockCollision(level, origin, footPosPlusFractionOfHeight(entity, 0.5F),
						MiteRaycastPolicies.FOR_PHYSICAL_REACH_NARROW)
				|| checkForNoBlockCollision(level, origin, footPosPlusFractionOfHeight(entity, 0.75F),
						MiteRaycastPolicies.FOR_PHYSICAL_REACH_NARROW);
	}

	/** canonical {@code abw.checkForNoBlockCollision(atc origin, atc limit, RaycastPolicies policies)}。 */
	public static boolean checkForNoBlockCollision(net.minecraft.world.level.Level level, Vec3 origin, Vec3 limit,
			MiteRaycastPolicies policies) {
		return performVsBlocks(level, origin, limit, policies, null) == null;
	}

	/**
	 * canonical {@code of.getFootPosPlusFractionOfHeight(float fraction)}：
	 * {@code (x, getFootPosY() + height * fraction, z)}。
	 */
	public static Vec3 footPosPlusFractionOfHeight(net.minecraft.world.entity.Entity entity, float fraction) {
		return new Vec3(entity.getX(), entity.getY() + (double) (entity.getBbHeight() * fraction), entity.getZ());
	}

	/**
	 * canonical {@code nn.canEntityBeSeenFrom(x, y, z, max_range_sq, ignore_leaves)} 及其
	 * {@code of:2619-2628}（EntityLiving）覆写——R196 为虚分派，端口按接收者类型分支：
	 * <ul>
	 *   <li>EntityLiving：`centerPoint(=foot+0.5P)` 距离门 + **0.25/0.75 两档高度**方块射线；</li>
	 *   <li>Entity 基类：`getCenterPoint()` 距离门 + **单条中心射线**。</li>
	 * </ul>
	 */
	public static boolean canEntityBeSeenFrom(net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity entity, double x,
			double y, double z, double maxRangeSq, boolean ignoreLeaves) {
		Vec3 origin = new Vec3(x, y, z);
		MiteRaycastPolicies policies = MiteRaycastPolicies.forVision(ignoreLeaves);

		if (entity instanceof net.minecraft.world.entity.LivingEntity) {
			Vec3 center = footPosPlusFractionOfHeight(entity, 0.5F);

			if (center.distanceToSqr(origin) > maxRangeSq) {
				return false;
			}

			return checkForNoBlockCollision(level, origin, footPosPlusFractionOfHeight(entity, 0.25F), policies)
					|| checkForNoBlockCollision(level, origin, footPosPlusFractionOfHeight(entity, 0.75F), policies);
		}

		Vec3 center = entity.getBoundingBox().getCenter();

		if (origin.distanceToSqr(center) > maxRangeSq) {
			return false;
		}

		return checkForNoBlockCollision(level, origin, center, policies);
	}

	/** canonical {@code Raycast.performVsEntities:271-365}（multiple/single 两分支）。 */
	public static java.util.List<MiteRaycastCollision> performVsEntities(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.Entity originator, Vec3 origin, Vec3 limit, MiteRaycastPolicies policies) {
		return performVsEntities(level, originator, origin, limit, policies, entity -> true);
	}

	/**
	 * 同上，附加 {@code canCollideWith} 谓词以表达 R196
	 * {@code originator == null || !originator.cannotRaycastCollideWith(entity)}（工单 #40 投掷物：发射者 5 tick 排除）。
	 */
	public static java.util.List<MiteRaycastCollision> performVsEntities(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.Entity originator, Vec3 origin, Vec3 limit, MiteRaycastPolicies policies,
			java.util.function.Predicate<net.minecraft.world.entity.Entity> canCollideWith) {
		AABB box = new AABB(Math.min(origin.x, limit.x), Math.min(origin.y, limit.y), Math.min(origin.z, limit.z),
				Math.max(origin.x, limit.x), Math.max(origin.y, limit.y), Math.max(origin.z, limit.z));
		java.util.List<net.minecraft.world.entity.Entity> entities = level.getEntities(originator,
				box.inflate(1.0, 1.0, 1.0));
		boolean multiple = policies.getMultipleEntities();
		java.util.List<MiteRaycastCollision> collisions = multiple ? new java.util.ArrayList<>() : null;
		MiteRaycastCollision nearest = null;
		double nearestDistance = 0.0;

		for (net.minecraft.world.entity.Entity entity : entities) {
			if (!canCollideWith.test(entity)) {
				continue;
			}

			if (!policies.getNonCollidableEntityPolicy() && !r196IsPickable(entity)) {
				continue;
			}

			// R196 getCollisionBorderSize(originator) + modifyEffectiveCollisionBoxForRaycastFromEntity(box, originator)。
			AABB effective = r196ModifyEffectiveCollisionBoxForRaycastFromEntity(entity,
					entity.getBoundingBox().inflate(r196CollisionBorderSize(entity, originator)), originator);

			// A-310 / A-313: asx:286-289 is strict on all six faces; Raycast:339-342
			// immediately selects the first strictly containing entity in single mode, even after a zero-distance face hit.
			if (origin.x > effective.minX && origin.x < effective.maxX
					&& origin.y > effective.minY && origin.y < effective.maxY
					&& origin.z > effective.minZ && origin.z < effective.maxZ) {
				MiteRaycastCollision inside = MiteRaycastCollision.forEntity(entity, null, origin);
				if (!multiple) {
					return java.util.List.of(inside);
				}
				collisions.add(inside);
			} else {
				// SF-0073（canonical `Raycast.java:304-359` + `asx.java:286-289,374-455`）：R196 用六面**闭区间**候选求交，
				// 起点落在 max 面朝外时仍以原点为命中（距离 0）；现代 `AABB.clip` 只接受前向进入面且 `0 < s < 1`
				// ⇒ 该情形无交点。这里改用 canonical 候选求交。
				R196BoxFaceHit hit = r196FaceHitForBoxInternal(effective, origin, limit);

				if (hit != null) {
					MiteRaycastCollision collision = MiteRaycastCollision.forEntity(entity, null, hit.point());
					if (multiple) {
						collisions.add(collision);
					} else {
						// Raycast:347-352 keeps the first equal-distance hit, including float rounding.
						double distance = collision.distanceFromOriginToCollisionPoint(origin);
						if (nearest == null || distance < nearestDistance) {
							nearest = collision;
							nearestDistance = distance;
						}
					}
				}
			}
		}

		if (multiple) {
			collisions.sort(MiteRaycastSorting.comparator(origin));
			return collisions;
		}

		return nearest == null ? java.util.List.of() : java.util.List.of(nearest);
	}

	/**
	 * canonical {@code nn.L()}（射线可选中谓词；{@code Raycast.java:309/334} 的 {@code policies.getNonCollidableEntityPolicy() || entity.L()}）
	 * ——R196 为**虚分派**，端口按接收者类型分支。**全量枚举**（`verified-src` 中含 {@code public boolean L()} 且 {@code extends nn} 者共 14 个）：
	 * <ul>
	 *   <li>{@code nn}（基类，{@code nn:1719-1721}）：{@code false} ⇒ **默认拒绝**；</li>
	 *   <li>{@code of}（EntityLivingBase，{@code of:2291-2293}）：{@code !M && aN() > 0.0F}；</li>
	 *   <li>{@code oc}（**抽象基类** = {@code od} ItemFrame / {@code ol} Painting / {@code oe} LeashKnot，{@code oc:164-167}）：{@code true}；</li>
	 *   <li>{@code si}（EntityDragonPart，{@code si:26-28}）/ {@code sj}（EntityEnderCrystal，{@code sj:57-60}）：{@code true}；</li>
	 *   <li>{@code sk}（EntityDragon，{@code sk:517-519}）：{@code false}；</li>
	 *   <li>{@code sm}（EntityWither，{@code sm:406-409}）/ {@code sq}（EntityBoat，{@code sq:111-114}）/ {@code sr}（EntityFallingSand，{@code sr:49-52}）/
	 *       {@code st}（EntityMinecart，{@code st:180-183}）/ {@code tc}（EntityTNTPrimed，{@code tc:36-39}）：{@code !M}；</li>
	 *   <li>{@code uj}（HurtingProjectile 基类，{@code uj:230-233}）：{@code true}；{@code uo}（小火球，{@code uo:31-34}）/ {@code uv}（凋灵之首，{@code uv:62-65}）：{@code false}；</li>
	 *   <li>{@code uh}（箭，{@code uh}）：**无覆写** ⇒ 基类 {@code false}。</li>
	 * </ul>
	 * <p>{@code si/sj/sk/sm/sq/sr/st/tc} 与 26.3 的对应已由 canonical 字段/音效/NBT/包围箱证据确证（见
	 * {@code tasks/40-projectile-flight-stations.md}）。**其余一切实体（含未在 R196 覆写的 {@code oa} 经验球、{@code ss} 物品等）⇒ {@code false}**。
	 * <p><b>2026-10-16 roll13b 纠正</b>：`nt.java:150 a(ss.class,"Item",1)` ⇒ `ss` = **EntityItem**；`oc` = **抽象基类**
	 * （子类 `od`=ItemFrame/`oe`=LeashKnot/`ol`=Painting）⇒ 旧端口把 `oc` 当 EntityItem 系**误标**（现已改为
	 * `BlockAttachedEntity`；物品不再被射线选中）。
	 */
	public static boolean r196IsPickable(net.minecraft.world.entity.Entity entity) {
		if (entity instanceof net.minecraft.world.entity.decoration.BlockAttachedEntity) {
			return true;   // oc:164-167（oc 为抽象基类；子类 od(ItemFrame)/oe(LeashKnot)/ol(Painting)，nt:9/8/18）
		}

		if (entity instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow) {
			return false;  // uh：无 L() 覆写 ⇒ nn.L() = false
		}

		if (entity instanceof net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile) {
			return !(entity instanceof net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball)
					&& !(entity instanceof net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull);   // uj=true，uo/uv=false
		}

		if (entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
			return false;  // sk:517-519
		}

		if (entity instanceof net.minecraft.world.entity.boss.wither.WitherBoss) {
			return !entity.isRemoved();   // sm:406-409
		}

		if (entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragonPart
				|| entity instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) {
			return true;   // si:26-28 / sj:57-60
		}

		if (entity instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat
				|| entity instanceof net.minecraft.world.entity.vehicle.minecart.AbstractMinecart
				|| entity instanceof net.minecraft.world.entity.item.FallingBlockEntity
				|| entity instanceof net.minecraft.world.entity.item.PrimedTnt) {
			return !entity.isRemoved();   // sq:111-114 / st:180-183 / sr:49-52 / tc:36-39
		}

		if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
			return !living.isRemoved() && living.getHealth() > 0.0F;   // of:2291-2293
		}

		return false;   // nn:1719-1721 基类
	}

	/**
	 * canonical {@code nn.getCollisionBorderSize(nn for_raycast_from_this_entity)}（{@code nn:2107-2111}）：
	 * {@code for_raycast_from_this_entity instanceof un|uj|ul ? 0.3F : 0.1F}；覆写：{@code oc:256-259} = {@code 0.0F}、
	 * {@code uj:235-238} = {@code 1.0F}（{@code uo}/{@code uv} 继承 {@code uj} 的 1.0F）。
	 * <p>{@code un|uj|ul} 在现代以 {@code Projectile} 家族表达（箭/投掷物/火球/投掷物品）。
	 */
	public static float r196CollisionBorderSize(net.minecraft.world.entity.Entity candidate,
			net.minecraft.world.entity.Entity originator) {
		if (candidate instanceof net.minecraft.world.entity.decoration.BlockAttachedEntity) {
			return 0.0F;   // oc:256-259（oc = ItemFrame/LeashKnot/Painting 抽象基类）
		}

		if (candidate instanceof net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile) {
			return 1.0F;
		}

		return originator instanceof net.minecraft.world.entity.projectile.Projectile ? 0.3F : 0.1F;
	}

	/**
	 * canonical {@code nn.modifyEffectiveCollisionBoxForRaycastFromEntity(asx, nn)}（{@code nn:2988-2992}）：
	 * {@code entity == this.n}（{@code n} = 骑乘本候选者，{@code nn:12}/{@code nn:2084}）⇒ {@code translate(0.0, -0.5, 0.0)}；
	 * 覆写 {@code rs:1510-1515}（**EntityHorse**，不调 super）⇒ {@code scale(0.5)}。
	 */
	public static AABB r196ModifyEffectiveCollisionBoxForRaycastFromEntity(net.minecraft.world.entity.Entity candidate,
			AABB effective, net.minecraft.world.entity.Entity originator) {
		if (originator != null && originator.getVehicle() == candidate) {
			// SF-0070：canonical `rs`（EntityHorse，variant 0..4 同一类）覆写 `nn:2988-2992` ⇒ 缩放 0.5；
			// 现代拆成 Horse/Donkey/Mule/SkeletonHorse/ZombieHorse 五类，公共基类 `AbstractHorse` 才等价于 `rs`。
			if (candidate instanceof net.minecraft.world.entity.animal.equine.AbstractHorse) {
				return r196Scale(effective, 0.5);   // rs:1510-1515
			}

			return effective.move(0.0, -0.5, 0.0);   // nn:2988-2992
		}

		return effective;
	}

	/** canonical {@code asx.scale(double amount)}（{@code asx:309-320}）：以箱中心为基准按 {@code amount} 缩放六面。 */
	public static AABB r196Scale(AABB box, double amount) {
		double centerX = (box.minX + box.maxX) * 0.5;
		double centerY = (box.minY + box.maxY) * 0.5;
		double centerZ = (box.minZ + box.maxZ) * 0.5;
		return new AABB(centerX + (box.minX - centerX) * amount, centerY + (box.minY - centerY) * amount,
				centerZ + (box.minZ - centerZ) * amount, centerX + (box.maxX - centerX) * amount,
				centerY + (box.maxY - centerY) * amount, centerZ + (box.maxZ - centerZ) * amount);
	}

	/** canonical {@code EnumEntityReachContext}。 */
	public enum EntityReachContext {
		FOR_MELEE_ATTACK,
		FOR_INTERACTION
	}

	/**
	 * canonical {@code uf.getBlockReachFromPoints(float partial_tick_time)}（{@code uf:2180-2186}）：
	 * {@code {eye − 0.25 − 0.375, eye − 0.25}}。
	 */
	public static Vec3[] getBlockReachFromPoints(net.minecraft.world.entity.Entity observer, float partialTick) {
		Vec3 camera = observer.getEyePosition(partialTick);
		Vec3 center = camera.add(0.0, -0.25, 0.0);

		return new Vec3[] { center.add(0.0, -0.375, 0.0), center };
	}

	/**
	 * canonical {@code uf.getReach(aqz block, int metadata)}（{@code uf:2136-2144}）：
	 * 创造 5.0；否则 {@code 2.75F + (有效方块 ? reach_bonus : 0)}。
	 */
	public static float getReachForBlock(net.minecraft.world.entity.player.Player player, BlockState state) {
		if (player.hasInfiniteMaterials()) {
			return 5.0F;
		}

		ItemStack held = player.getMainHandItem();

		if (held.isEmpty()) {
			return 2.75F;
		}

		MiteToolStats.Tool tool = MiteToolStats.of(held);
		return 2.75F + (tool != null && MiteToolStats.isEffective(tool, state) ? MiteToolStats.reachBonus(held) : 0.0F);
	}

	/**
	 * canonical {@code uf.getReach(EnumEntityReachContext context, nn entity)}（{@code uf:2146-2178}）。
	 * <p><b>登记</b>：{@code posY − yOffset} 差与 {@code adjustPlayerReachForAttacking/Interaction} 未建模（恒等）。
	 */
	public static float getReachForEntity(net.minecraft.world.entity.player.Player player, EntityReachContext context,
			net.minecraft.world.entity.Entity entity) {
		if (player.hasInfiniteMaterials()) {
			return 5.0F;
		}

		float elevationDifference = (float) (player.getY() - entity.getY());
		float heightAdvantage;

		if (elevationDifference < -0.5F) {
			heightAdvantage = (elevationDifference + 0.5F) * 0.5F;

			if (heightAdvantage < -1.0F) {
				heightAdvantage = -1.0F;
			}
		} else if (elevationDifference > 0.5F) {
			heightAdvantage = (elevationDifference - 0.5F) * 0.5F;

			if (heightAdvantage > 1.0F) {
				heightAdvantage = 1.0F;
			}
		} else {
			heightAdvantage = 0.0F;
		}

		ItemStack held = player.getMainHandItem();
		float bonus = held.isEmpty() ? 0.0F : MiteToolStats.reachBonus(held);

		return context == EntityReachContext.FOR_MELEE_ATTACK ? 1.5F + heightAdvantage + bonus
				: 2.5F + heightAdvantage + bonus;
	}

	/**
	 * canonical {@code Raycast.calcEntityBiasMethod2(double distance_to_entity_intersection, nn collided_entity)}：
	 * {@code -collision_border_size * 3.0F}；若起点为玩家且（物理伸手无命中，或该命中比实体更远 + 3×border）
	 * 则再加 0.75F。
	 * <p>{@code collision_border_size} = {@link #r196CollisionBorderSize}（R196 {@code nn.getCollisionBorderSize}）。
	 */
	private static float calcEntityBiasMethod2(net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity originator,
			Vec3 origin, Vec3 limit, double distanceToEntity,
			net.minecraft.world.entity.Entity collidedEntity) {
		float entityBias = -r196CollisionBorderSize(collidedEntity, originator) * 3.0F;

		if (originator instanceof net.minecraft.world.entity.player.Player) {
			MiteRaycastCollision rc = performVsBlocks(level, origin, limit, MiteRaycastPolicies.FOR_PHYSICAL_REACH,
					null);

			if (rc == null || rc.distanceFromOriginToCollisionPoint(origin) > distanceToEntity
					+ (double) (r196CollisionBorderSize(collidedEntity, originator) * 3.0F)) {
				entityBias += 0.75F;
			}
		}

		return entityBias;
	}

	/** canonical {@code Raycast.getNearestCollision()}（方块/实体最近，含 {@code calcEntityBiasMethod2} 偏置）。 */
	private static MiteRaycastCollision getNearestCollision(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.Entity originator, Vec3 origin, Vec3 limit, MiteRaycastCollision blockCollision,
			MiteRaycastCollision nearestEntityCollision) {
		if (blockCollision == null && nearestEntityCollision == null) {
			return null;
		}

		if (nearestEntityCollision == null) {
			return blockCollision;
		}

		if (blockCollision == null) {
			return nearestEntityCollision;
		}

		double distanceToBlock = blockCollision.distanceFromOriginToCollisionPoint(origin);
		double distanceToEntity = nearestEntityCollision.distanceFromOriginToCollisionPoint(origin);
		float entityBias = calcEntityBiasMethod2(level, originator, origin, limit, distanceToEntity,
				nearestEntityCollision.entityHit());

		return distanceToEntity - (double) entityBias <= distanceToBlock ? nearestEntityCollision : blockCollision;
	}

	/**
	 * canonical {@code Raycast.getNearestCollisionReachableByObserver(EnumEntityReachContext, float partial_tick)}：
	 * 方块命中 → 用玩家 {@code getReach(block, metadata)} + {@code getBlockReachFromPoints} 两点距离校验；
	 * 实体命中 → 用 {@code getReach(context, entity)}（context 为 null 时 16.0）校验。
	 */
	public static MiteRaycastCollision getNearestCollisionReachableByObserver(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.Entity originator, Vec3 origin, Vec3 limit, MiteRaycastCollision nearestRc,
			EntityReachContext entityReachContext, float partialTick) {
		if (nearestRc == null) {
			return null;
		}

		if (nearestRc.blockHit() != null) {
			Vec3[] reachPoints;
			double reach;

			if (originator instanceof net.minecraft.world.entity.player.Player player) {
				reach = getReachForBlock(player, level.getBlockState(nearestRc.blockHit()));
				reachPoints = getBlockReachFromPoints(originator, partialTick);
			} else {
				reach = 16.0;
				reachPoints = new Vec3[] { originator instanceof net.minecraft.world.entity.LivingEntity
						? footPosPlusFractionOfHeight(originator, 0.75F)
						: originator.getBoundingBox().getCenter() };
			}

			Vec3 blockCenter = new Vec3(nearestRc.blockHit().getX() + 0.5, nearestRc.blockHit().getY() + 0.5,
					nearestRc.blockHit().getZ() + 0.5);

			for (Vec3 point : reachPoints) {
				// atc.d -> ls.a(double): sqrt is rounded to float before widening to double.
				if ((double) (float) point.distanceTo(blockCenter) <= reach) {
					return nearestRc;
				}
			}

			return null;
		}

		double reach = entityReachContext == null ? 16.0
				: (originator instanceof net.minecraft.world.entity.player.Player player
						? getReachForEntity(player, entityReachContext, nearestRc.entityHit())
						: 16.0);

		return nearestRc.distanceFromOriginToCollisionPoint(origin) <= reach ? nearestRc : null;
	}

	/**
	 * canonical {@code uf.getSelectedObject(float partial_tick, boolean hit_liquids, boolean include_non_collidable_entities, EnumEntityReachContext entity_reach_context)}
	 * （{@code uf:2192-2207}）：{@code !inBed && !isGhost && !inTournament} 时以 16.0 距离、
	 * {@code for_selection(hit_liquids)} 做 {@code performVsBlocksAndEntities}，再按观察者伸手过滤。
	 * <p><b>登记</b>：{@code isGhost} ↔ {@code isSpectator()}；{@code isZevimrgvInTournament}（禁移植）略；
	 * partial_tick 以 1.0F 表达。
	 */
	public static MiteRaycastCollision getSelectedObject(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.player.Player player, boolean hitLiquids, boolean includeNonCollidableEntities,
			EntityReachContext entityReachContext) {
		if (player.isSleeping() || player.isSpectator()) {
			return null;
		}

		MiteRaycastPolicies policies = MiteRaycastPolicies.forSelection(hitLiquids);

		if (includeNonCollidableEntities) {
			policies = policies.getMutableCopy().setIncludeNonCollidableEntities(true);
		}

		Vec3 origin = player.getEyePosition();
		Vec3 limit = origin.add(player.getViewVector(1.0F).scale(16.0));
		MiteRaycastCollision blockCollision = performVsBlocks(level, origin, limit, policies, null);
		MiteRaycastCollision entityCollision = nearestEntityCollision(level, player, origin, limit, policies);
		MiteRaycastCollision nearest = getNearestCollision(level, player, origin, limit, blockCollision,
				entityCollision);

		return getNearestCollisionReachableByObserver(level, player, origin, limit, nearest, entityReachContext, 1.0F);
	}

	/** canonical {@code aqz.a(metadata, hit_liquids)} + {@code aqz.tryRaycastVsBlock}。 */
	private static MiteRaycastCollision tryBlock(net.minecraft.world.level.Level level, int x, int y, int z, Vec3 origin, Vec3 limit,
			MiteRaycastPolicies policies, IntPredicate fullyImpeded, boolean hitLiquids, Vec3 distanceOrigin) {
		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = level.getBlockState(pos);

		if (state.isAir() || (!hitLiquids && state.liquid())) {
			return null;
		}

		if (policies.ignoreBlock(state, level, pos, fullyImpeded, policies.isThirdPersonView())) {
			return null;
		}

		boolean selectionRay = policies == MiteRaycastPolicies.FOR_SELECTION_HIT_LIQUIDS
				|| policies == MiteRaycastPolicies.FOR_SELECTION_IGNORE_LIQUIDS;
		var shape = state.getCollisionShape(level, pos);
		// arm/aqz raycasts test vine state bounds after the impedance gate, even
		// for projectiles. The physical shape is empty in the modern API.
		if (shape.isEmpty() && state.is(net.minecraft.world.level.block.Blocks.VINE)) shape = state.getShape(level, pos);

		// SF-0072（canonical `uf.java:2192-2203` + `Raycast.java:137-144`）：**玩家选择**射线对锅（`anj`）与漏斗
		// （`aot`）按整立方体 [0,1]^3 求交；普通路径的canonical数组由 r196RaycastBoxes 提供。
		// 端口原先只在碰撞形状为空时回退 outline，故锅/漏斗永远打在内底或收窄面上。
		if (selectionRay && (state.getBlock() instanceof net.minecraft.world.level.block.AbstractCauldronBlock
				|| state.getBlock() instanceof net.minecraft.world.level.block.HopperBlock)) {
			shape = net.minecraft.world.phys.shapes.Shapes.block();
		}

		// O-305: canonical selection uses getCollisionBoundsCombined(..., true), i.e. it also tests the
		// non-solid shape. Blocks whose collision box is empty (vines / short_grass / tall_grass) could
		// otherwise never be targeted. ONLY the two selection policies fall back to the outline shape;
		// vision and physical-reach raycasts keep using collision shapes (combat / line of sight unchanged).
		if (shape.isEmpty()
				&& (policies == MiteRaycastPolicies.FOR_SELECTION_HIT_LIQUIDS
						|| policies == MiteRaycastPolicies.FOR_SELECTION_IGNORE_LIQUIDS)) {
			shape = state.getShape(level, pos);
		}

		// SF-0080（canonical `aqz.java:42-43` + `ape/apc`）：`hit_liquids=true` 时**源水**（metadata 0）以整立方体参与
		// 求交，故伸手内深水面水下（无侧底/实体命中）也能被空碗命中；流水（非 0 metadata）不一概准入。
		if (hitLiquids && shape.isEmpty() && state.getFluidState().isSource()) {
			shape = net.minecraft.world.phys.shapes.Shapes.block();
		}

		// SF-0081：canonical `aqz` 的蜘蛛网 `getCollisionBounds` 返回 null，但射线仍按**默认单位箱**命中
		// （`aqz.java:1084-1089`）；现代 cobweb 无碰撞形状 ⇒ 视线射线改为整立方体，保证第二块网能截断。
		if (shape.isEmpty() && state.is(net.minecraft.world.level.block.Blocks.COBWEB)
				&& (policies == MiteRaycastPolicies.FOR_VISION_STANDARD
						|| policies == MiteRaycastPolicies.FOR_VISION_IGNORE_LEAVES)) {
			shape = net.minecraft.world.phys.shapes.Shapes.block();
		}
		// A-314 / A-315: aqz:1434-1443 accepts exactly the canonical six-face result,
		// including segment endpoints, and returns null when no face is crossed (even for an inside segment).
		Vec3 localOrigin = origin.subtract(x, y, z);
		Vec3 localLimit = limit.subtract(x, y, z);
		List<AABB> boxes = selectionRay && isR196Wall(state)
				? List.of(r196WallSelectionBox(level, pos))
				: r196RaycastBoxes(state, selectionRay, shape.toAabbs());
		R196BoxFaceHit exactHit = r196FaceHitPoint(boxes, localOrigin, localLimit, distanceOrigin, pos);
		if (exactHit == null) {
			return null;
		}
		Vec3 hitPoint = exactHit.point().add(x, y, z);
		Direction faceHit = exactHit.face();

		return MiteRaycastCollision.forBlock(pos, (float) (hitPoint.x - x), (float) (hitPoint.y - y),
				(float) (hitPoint.z - z), 0, MiteRaycastCollision.neighborFromFace(pos, faceHit), faceHit, hitPoint);
	}

	private static boolean isR196Wall(BlockState state) {
		return state.is(net.minecraft.world.level.block.Blocks.COBBLESTONE_WALL)
				|| state.is(net.minecraft.world.level.block.Blocks.MOSSY_COBBLESTONE_WALL);
	}

	/** arn:23-76: selection is one box, distinct from the 1.5-high physical collision. */
	private static AABB r196WallSelectionBox(net.minecraft.world.level.Level level, BlockPos pos) {
		boolean north = r196WallConnects(level.getBlockState(pos.north()));
		boolean south = r196WallConnects(level.getBlockState(pos.south()));
		boolean west = r196WallConnects(level.getBlockState(pos.west()));
		boolean east = r196WallConnects(level.getBlockState(pos.east()));
		boolean ns = north && south && !west && !east;
		boolean ew = west && east && !north && !south;
		return new AABB(west ? 0 : ns ? 0.3125 : 0.25, 0, north ? 0 : ew ? 0.3125 : 0.25,
				east ? 1 : ns ? 0.6875 : 0.75, ns || ew ? 0.8125 : 1,
				south ? 1 : ew ? 0.6875 : 0.75);
	}

	private static boolean r196WallConnects(BlockState state) {
		return isR196Wall(state) || state.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock
				|| (!(state.getBlock() instanceof net.minecraft.world.level.block.FenceBlock)
						&& MiteBlockSolidity.isAlwaysSolid(state) && MiteR196BlockFaces.isAlwaysOpaqueStandardFormCube(state)
						&& !state.is(net.minecraft.tags.BlockTags.WOOL));
	}

	/** A-316 / A-319 / A-320 / A-321 / A-322 / A-328: raycast bounds are distinct from entity physics.
	 * Preserve canonical array order: aqz:1410-1427 tests arrays directly, otherwise tests the state bounds.
	 */
	private static List<AABB> r196RaycastBoxes(BlockState state, boolean selectionRay, List<AABB> hostBoxes) {
		if (state.getBlock() instanceof net.minecraft.world.level.block.AbstractCauldronBlock
				|| state.getBlock() instanceof net.minecraft.world.level.block.HopperBlock) {
			if (selectionRay) {
				return List.of(new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0));
			}
			// anj:40-48 / aot:32-41: bottom, west, north, east, south (no union/decomposition).
			double bottom = state.getBlock() instanceof net.minecraft.world.level.block.HopperBlock ? 0.625 : 0.3125;
			return List.of(new AABB(0.0, 0.0, 0.0, 1.0, bottom, 1.0),
					new AABB(0.0, 0.0, 0.0, 0.125, 1.0, 1.0),
					new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 0.125),
					new AABB(0.875, 0.0, 0.0, 1.0, 1.0, 1.0),
					new AABB(0.0, 0.0, 0.875, 1.0, 1.0, 1.0));
		}
		if (state.is(net.minecraft.world.level.block.Blocks.BREWING_STAND)) {
			// and:6: post first, then the full-width base, including their overlap.
			return List.of(new AABB(0.4375, 0.0, 0.4375, 0.5625, 0.875, 0.5625),
					new AABB(0.0, 0.0, 0.0, 1.0, 0.125, 1.0));
		}
		if (state.is(net.minecraft.world.level.block.Blocks.CACTUS)
				|| state.is(net.minecraft.world.level.block.Blocks.SOUL_SAND)) {
			// aqz:1425-1426 / ang / aqn: single physical box does not replace default full state bounds.
			return List.of(new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0));
		}
		if (state.is(net.minecraft.world.level.block.Blocks.CAKE)) {
			// anh:22-27: state/raycast top is 1/2, not the physical collision top 7/16.
			int bites = state.getValue(net.minecraft.world.level.block.CakeBlock.BITES);
			if (bites < 6) {
				return List.of(new AABB((1 + bites * 2) / 16.0F, 0.0, 0.0625F,
						0.9375F, 0.5F, 0.9375F));
			}
		}
		if (state.is(net.minecraft.world.level.block.Blocks.FARMLAND)) {
			// aof:9: state/raycast top is 15/16, despite its full physical collision box.
			return List.of(new AABB(0.0, 0.0, 0.0, 1.0, 0.9375, 1.0));
		}
		if (state.is(net.minecraft.world.level.block.Blocks.SNOW)) {
			// arf:38-45: raycast depth is n/8, rather than non-item entity physics (n-1)/8.
			return List.of(new AABB(0.0, 0.0, 0.0, 1.0,
					state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) * 0.125, 1.0));
		}
		return hostBoxes;
	}

	/** canonical {@code asx.calculateIntercept} candidate (face + intercept point) for one collision box. */
	private record R196BoxFaceHit(Direction face, Vec3 point) {
	}

	/**
	 * canonical {@code asx.calculateIntercept(abw world, atc par1Vec3, atc par2Vec3)}（{@code asx:374-555}）
	 * 的**面选择**逐式表达（只取面，不取点）。
	 *
	 * <pre>
	 * dx = par1Vec3.c - par2Vec3.c; dy = ...; dz = ...;                       // asx:375-377
	 * if (dx*dx < 1.0E-7F) { var7 = var8 = null; }                           // asx:380-388  (X 轴近似平行 -> 两个候选都丢弃)
	 * else { t = (minX - par2Vec3.c) / dx -> var7(WEST); t = (maxX - ...) -> var8(EAST); }  // t ∈ [0,1] 才留
     * ... 同法 var9=BOTTOM(minY) / var10=TOP(maxY) / var11=NORTH(minZ) / var12=SOUTH(maxZ)  // asx:390-412
	 * 每个候选还要通过「另两轴落在箱内（闭区间）」检查                                     // asx:414-436
	 * 取距 par1Vec3（**推进后的起点**）最近者；比较用严格 &lt;，故平手时先后序即优先级：         // asx:438-531
	 *   WEST &gt; EAST &gt; BOTTOM &gt; TOP &gt; NORTH &gt; SOUTH
	 * 命中面 = 选中的候选点，取不到任何候选 ⇒ null                                     // asx:533-554
	 * </pre>
	 *
	 * <p>与 26.3 {@code AABB.getDirection} 的差别（登记，非本次改动）：① 近似平行阈值 canonical 用
	 * {@code d*d < 1.0E-7F}（|d| &lt; 3.16e-4），26.3 用 {@code |d| &gt; 1.0E-7}；② canonical 的 t 取闭区间
	 * {@code [0,1]}，26.3 用严格 {@code 0 &lt; s &lt; scale}。边界处（起点正好落在方块面上）二者可不同 ⇒
	 * 本类以 canonical 为准，六面无候选时返回 null，不使用现代clip回退。
	 */
	public static Direction r196FaceHitForBox(AABB box, Vec3 origin, Vec3 limit) {
		R196BoxFaceHit hit = r196FaceHitForBoxInternal(box, origin, limit);
		return hit == null ? null : hit.face();
	}

	private static R196BoxFaceHit r196FaceHitForBoxInternal(AABB box, Vec3 origin, Vec3 limit) {
		double dx = origin.x - limit.x;
		double dy = origin.y - limit.y;
		double dz = origin.z - limit.z;
		Vec3 west = r196Candidate(box, limit, dx, dy, dz, box.minX, 0);
		Vec3 east = r196Candidate(box, limit, dx, dy, dz, box.maxX, 0);
		Vec3 bottom = r196Candidate(box, limit, dx, dy, dz, box.minY, 1);
		Vec3 top = r196Candidate(box, limit, dx, dy, dz, box.maxY, 1);
		Vec3 north = r196Candidate(box, limit, dx, dy, dz, box.minZ, 2);
		Vec3 south = r196Candidate(box, limit, dx, dy, dz, box.maxZ, 2);

		if (!r196Within(box, west, 0)) {
			west = null;
		}

		if (!r196Within(box, east, 0)) {
			east = null;
		}

		if (!r196Within(box, bottom, 1)) {
			bottom = null;
		}

		if (!r196Within(box, top, 1)) {
			top = null;
		}

		if (!r196Within(box, north, 2)) {
			north = null;
		}

		if (!r196Within(box, south, 2)) {
			south = null;
		}

		Vec3 chosen = null;
		Direction face = null;
		Vec3[] points = { west, east, bottom, top, north, south };
		Direction[] faces = { Direction.WEST, Direction.EAST, Direction.DOWN, Direction.UP, Direction.NORTH,
				Direction.SOUTH };

		for (int i = 0; i < points.length; i++) {
			if (points[i] == null) {
				continue;
			}

			if (chosen == null || r196DistanceSquared(points[i], origin) < r196DistanceSquared(chosen, origin)) {
				chosen = points[i];
				face = faces[i];
			}
		}

		return chosen == null ? null : new R196BoxFaceHit(face, chosen);
	}

	/**
	 * canonical {@code asx:380-412} 的单个候选：轴近似平行（{@code d*d < 1.0E-7F}）⇒ null；
	 * 否则 {@code t = (plane - limit) / d}，仅 {@code 0 &lt;= t &lt;= 1} 才有点（点 = {@code limit + d*t}）。
	 *
	 * @param axis 0 = X、1 = Y、2 = Z
	 */
	private static Vec3 r196Candidate(AABB box, Vec3 limit, double dx, double dy, double dz, double plane, int axis) {
		double d = axis == 0 ? dx : (axis == 1 ? dy : dz);
		if (d * d < 1.0E-7F) {
			return null;
		}

		double base = axis == 0 ? limit.x : (axis == 1 ? limit.y : limit.z);
		double t = (plane - base) / d;
		if (!(t >= 0.0 && t <= 1.0)) {
			return null;
		}

		return new Vec3(limit.x + dx * t, limit.y + dy * t, limit.z + dz * t);
	}

	/** canonical {@code asx:414-436}：候选点在**另两轴**上须落在箱内（闭区间）。 */
	private static boolean r196Within(AABB box, Vec3 point, int axis) {
		if (point == null) {
			return true;
		}

		if (axis == 0) {
			return point.y >= box.minY && point.y <= box.maxY && point.z >= box.minZ && point.z <= box.maxZ;
		}

		if (axis == 1) {
			return point.x >= box.minX && point.x <= box.maxX && point.z >= box.minZ && point.z <= box.maxZ;
		}

		return point.x >= box.minX && point.x <= box.maxX && point.y >= box.minY && point.y <= box.maxY;
	}

	private static double r196DistanceSquared(Vec3 point, Vec3 origin) {
		double dx = point.x - origin.x;
		double dy = point.y - origin.y;
		double dz = point.z - origin.z;
		return dx * dx + dy * dy + dz * dz;
	}

	/** A-317: Raycast:531-545 -> RaycastCollision:204-205 -> atc:84-88 -> ls:18-19.
	 * Cross-box distances are float sqrt widened to double; ties keep the first box.
	 */
	public static R196BoxFaceHit r196FaceHitPoint(List<AABB> boxes, Vec3 origin, Vec3 limit) {
		return r196FaceHitPoint(boxes, origin, limit, origin, BlockPos.ZERO);
	}

	private static R196BoxFaceHit r196FaceHitPoint(List<AABB> boxes, Vec3 origin, Vec3 limit,
			Vec3 distanceOrigin, BlockPos blockPos) {
		R196BoxFaceHit best = null;
		double shortest = 0.0;

		for (AABB box : boxes) {
			R196BoxFaceHit hit = r196FaceHitForBoxInternal(box, origin, limit);
			if (hit == null) {
				continue;
			}
			// Canonical compares translated world hit points against the ray's unadvanced origin.
			Vec3 worldPoint = hit.point().add(blockPos.getX(), blockPos.getY(), blockPos.getZ());
			double distance = (double) (float) Math.sqrt(r196DistanceSquared(worldPoint, distanceOrigin));
			if (best == null || distance < shortest) {
				best = hit;
				shortest = distance;
			}
		}
		return best;
	}

	public static Direction r196FaceHit(List<AABB> boxes, Vec3 origin, Vec3 limit, Direction fallback) {
		R196BoxFaceHit hit = r196FaceHitPoint(boxes, origin, limit);
		return hit == null ? fallback : hit.face();
	}
}
