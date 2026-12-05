package com.mite.content;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * R196 凝胶方块族（{@code EntityCubic}）**寻物/捕猎目标选择**的纯查询助手。
 * 逐式对应 canonical {@code EntityCubic.java} 与 {@code abw.java}：
 *
 * <ul>
 *   <li>{@code EntityCubic.getClosestDissolvableEntityItem:127-155}：包围盒内**可溶解物品实体**的最近一个
 *       （{@code !M && getHealth() > 0 && d().isHarmedBy(damageType)} + 所在方块「非实心或可溶解」+ 可选可视/可达）。</li>
 *   <li>{@code abw.getClosestPrey:5046-5070}：包围盒内 {@code preysUpon} 的最近活体。</li>
 *   <li>{@code abw.getClosestVulnerablePlayer:4945-4982}：最近「可被攻击」玩家（潜行 ×0.8、隐形 ×0.7×护甲可见度，
 *       排除幽灵/锦标赛/宽限/创造）。</li>
 *   <li>{@code EntityCubic.preysUpon:118-121}：{@code attacksAnimals && isTrueAnimal || attacksVillagers && 村民}。</li>
 * </ul>
 *
 * <p><b>登记（端口近似）</b>：① {@code isGhost()} ↔ {@code isSpectator()}（沿用端口既有约定）；
 * {@code isZevimrgvInTournament()} / {@code isImmuneByGrace()} ↔ 恒 false（锦标赛/断线宽限均不移植）；
 * ② {@code aqz.isSolid(metadata)} ↔ 现代 {@code BlockState.isSolid()}；③ 距离用现代 3D 欧氏距离；
 * ④ {@code break;}/{@code d(nn)} 的距离为**非平方**（{@code distanceTo}）。
 */
public final class MiteCubeAi {
	private MiteCubeAi() {
	}

	/** R196 {@code AABB.c().scaleXZ(factor)}（仅缩放 XZ，绕中心；Y 不变）。 */
	public static AABB scaleXZ(AABB box, double factor) {
		double centerX = (box.minX + box.maxX) * 0.5;
		double centerZ = (box.minZ + box.maxZ) * 0.5;
		return new AABB(centerX + (box.minX - centerX) * factor, box.minY,
				centerZ + (box.minZ - centerZ) * factor, centerX + (box.maxX - centerX) * factor,
				box.maxY, centerZ + (box.maxZ - centerZ) * factor);
	}

	/**
	 * R196 {@code EntityGelatinousCube.getJumpDelay:114-117}（凝胶族：无目标 {@code nextInt(81)+40}，有目标 {@code 10}）
	 * ／{@code tl.getJumpDelay}（岩浆怪：有目标 {@code 20}）。
	 */
	public static int jumpDelay(AbstractCubeMob self, Entity target) {
		return target == null ? self.getRandom().nextInt(81) + 40 : (isMagmaCube(self) ? 20 : 10);
	}

	/** R196 {@code EntityCubic.isGelatinousCube():474-476} = {@code instanceof EntityGelatinousCube}（原版史莱姆 + Jelly/Blob/Ooze/Pudding）。 */
	public static boolean isGelatinousCube(AbstractCubeMob self) {
		return self instanceof net.minecraft.world.entity.monster.cubemob.Slime;
	}

	/** R196 {@code EntityCubic.isOoze():494-496}。 */
	public static boolean isOoze(AbstractCubeMob self) {
		return self instanceof MiteOoze;
	}

	/** R196 {@code EntityCubic.isAcidic():510-512} = {@code isOoze() || isPudding()}。 */
	public static boolean isAcidic(AbstractCubeMob self) {
		return self instanceof MiteOoze || self instanceof MitePudding;
	}

	/** R196 {@code EntityCubic.isMagmaCube():502-504}。 */
	public static boolean isMagmaCube(AbstractCubeMob self) {
		return self instanceof MagmaCube;
	}

	/** R196 {@code EntityCubic.seeksItems():114-116} = {@code isGelatinousCube()}。 */
	public static boolean seeksItems(AbstractCubeMob self) {
		return isGelatinousCube(self);
	}

	/**
	 * R196 {@code EntityCubic.preysUpon:118-121} =
	 * {@code attacksAnimals() && entity.isTrueAnimal() || attacksVillagers() && entity instanceof ub}；
	 * 凝胶族 {@code attacksAnimals/Villagers} 恒 true（{@code EntityGelatinousCube:470-478}），
	 * 岩浆怪（{@code tl:206-213}）两只均 false。
	 */
	public static boolean preysUpon(AbstractCubeMob self, LivingEntity entity) {
		if (isMagmaCube(self)) {
			return false;
		}

		return MitePredation.isTrueAnimal(entity) || entity instanceof net.minecraft.world.entity.npc.villager.Villager;
	}

	/** R196 {@code ss.d}（物品溶解生命，缺省 5；{@code ss:4/835-837}）。 */
	public static int itemDissolveHealth(ItemEntity item) {
		return ((com.mite.mixin.ItemEntityHealthAccessor) (Object) item).mite$getHealth();
	}

	private static int dissolvePeriod(AbstractCubeMob self, BlockState state) {
		return isAcidic(self) ? MiteBlockDissolve.acidPeriod(state) : MiteBlockDissolve.pepsinPeriod(state);
	}

	/** R196 {@code EntityCubic.getClosestDissolvableEntityItem:127-155}。 */
	public static ItemEntity closestDissolvableEntityItem(AbstractCubeMob self, double maxDistance,
			boolean requiresLineOfSight, boolean requiresPath) {
		Level level = self.level();
		List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class,
				self.getBoundingBox().inflate(maxDistance, maxDistance, maxDistance));

		if (items.isEmpty()) {
			return null;
		}

		ItemEntity closest = null;
		float closestDistance = 0.0F;

		for (ItemEntity item : items) {
			// OPT-20: a candidate that cannot beat the current best is skipped before LOS/path checks
			// (those checks are side-effect free, so the chosen item is identical).
			if (closest != null && !(self.distanceTo(item) < closestDistance)) continue;
			if (!item.isRemoved() && itemDissolveHealth(item) > 0
					&& MiteItemDissolve.isHarmedBy(item.getItem(), isAcidic(self))) {
				BlockPos pos = item.blockPosition();
				BlockState state = level.getBlockState(pos);

				// canonical：block == null || !block.isSolid(metadata) || getDissolvePeriod(...) != -1
				if ((state.isAir() || !state.isSolid() || dissolvePeriod(self, state) != -1)
						&& (!requiresLineOfSight || self.hasLineOfSight(item))
						&& (!requiresPath || canPathTo(self, item.blockPosition(), (int) maxDistance))) {
					float distance = self.distanceTo(item);

					if (closest == null || distance < closestDistance) {
						closest = item;
						closestDistance = distance;
					}
				}
			}
		}

		return closest;
	}

	/** R196 {@code abw.getClosestPrey:5046-5070}。 */
	public static LivingEntity closestPrey(AbstractCubeMob self, double maxDistance,
			boolean requiresLineOfSight, boolean requiresPath) {
		Level level = self.level();
		List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class,
				self.getBoundingBox().inflate(maxDistance, maxDistance, maxDistance));

		if (targets.isEmpty()) {
			return null;
		}

		LivingEntity closest = null;
		float closestDistance = 0.0F;

		for (LivingEntity target : targets) {
			if (closest != null && !(self.distanceTo(target) < closestDistance)) continue; // OPT-20
			if (!target.isRemoved() && target.isAlive() && preysUpon(self, target)
					&& (!requiresLineOfSight || self.hasLineOfSight(target))
					&& (!requiresPath || canPathTo(self, target.blockPosition(), (int) maxDistance))) {
				float distance = self.distanceTo(target);

				if (closest == null || distance < closestDistance) {
					closest = target;
					closestDistance = distance;
				}
			}
		}

		return closest;
	}

	/**
	 * R196 {@code abw.getClosestVulnerablePlayer:4945-4982}。
	 * 视觉点 = {@code attacker.u, attacker.v + attacker.P/2, attacker.w}。
	 */
	public static Player closestVulnerablePlayer(net.minecraft.world.entity.Mob self, double maxDistance, boolean requiresLineOfSight) {
		Level level = self.level();
		double x = self.getX();
		double y = self.getY() + self.getBbHeight() / 2.0;
		double z = self.getZ();
		double closest = -1.0;
		Player result = null;

		for (Player player : level.players()) {
			if (isGhost(player) || isZevimrgvInTournament(player) || isImmuneByGrace(player)
					|| player.isCreative() || !player.isAlive()) {
				continue;
			}

			double distSq = player.distanceToSqr(x, y, z);
			double range = maxDistance;

			if (player.isShiftKeyDown()) {                    // R196 ah() = isSneaking
				range *= 0.8;
			}

			if (player.isInvisible()) {                       // R196 aj() = isInvisible
				float armor = armorVisibility(player);         // R196 bx() = 非空护甲槽占比

				if (armor < 0.1F) {
					armor = 0.1F;
				}

				range *= 0.7 * armor;
			}

			if ((maxDistance < 0.0 || distSq < range * range) && (closest == -1.0 || distSq < closest)
					&& (!requiresLineOfSight || self.hasLineOfSight(player))) {
				closest = distSq;
				result = player;
			}
		}

		return result;
	}

	/** Canonical og.canPathTo:1464-1471: exact final node, with an independent search bound. */
	private static boolean canPathTo(AbstractCubeMob self, BlockPos target, int maxDistance) {
		// og.canPathTo:1465 走 navigator.getPathToXYZ：含 rf.java:204 的 !l() 入口门与 alg.java:30-32 的 32 格上限
		var path = navigatorFlags(self).findPath(target.getX(), target.getY(), target.getZ(), maxDistance);
		var end = path == null ? null : path.getEndNode();
		return end != null && end.x == target.getX() && end.y == target.getY() && end.z == target.getZ();
	}

	/**
	 * canonical {@code EntityCubic.java:13} {@code this.k().a(true)}：方块系生物构造期即「避水」（{@code rf.java:13} l=true，
	 * 对应现代 {@code canFloat=false} + WATER malus=-1）。R196 无 goal 重建，标志只需落地一次。
	 */
	private static MiteNavigatorFlags navigatorFlags(AbstractCubeMob self) {
		MiteNavigatorFlags flags = MiteNavigatorFlags.of(self);

		if (!flags.canonicalDefaultsApplied()) {
			flags.install().setAvoidsWater(true);
			flags.markCanonicalDefaultsApplied();
		}

		return flags;
	}

	/** R196 {@code uf.bx():1098-1107}：非空护甲槽数 / 4。 */
	private static float armorVisibility(Player player) {
		int worn = 0;

		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
				EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			if (!player.getItemBySlot(slot).isEmpty()) {
				worn++;
			}
		}

		return worn / 4.0F;
	}

	/** R196 {@code uf.isGhost():2253-2260}（用户名 "Dedicated_Server"）↔ 端口约定：旁观者。 */
	private static boolean isGhost(Player player) {
		return player.isSpectator();
	}

	/** R196 {@code uf.isZevimrgvInTournament()}（锦标赛，禁移植）→ 恒 false。 */
	private static boolean isZevimrgvInTournament(Player player) {
		return false;
	}

	/** R196 {@code uf.isImmuneByGrace():2408}（断线宽限，不移植 #47）→ 恒 false。 */
	private static boolean isImmuneByGrace(Player player) {
		return false;
	}
}
