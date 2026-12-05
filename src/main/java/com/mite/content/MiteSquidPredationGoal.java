package com.mite.content;

import com.mite.content.MiteMoon;
import com.mite.content.MitePredation;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/**
 * R196 sc.bl:209-254: nextInt(50), cached ae, movementVector, and fixed-order prey probes.
 * Full-cube intersections follow Raycast:588-635; the legacy dynamic/static water identity is
 * bridged through the preserved legacy {@code LiquidBlock.LEVEL} (0 = source, 8 = falling full),
 * see {@link #hasFullWaterLine(double, double, double)} — no adapter limitation remains.
 */
public class MiteSquidPredationGoal extends Goal {
	private final Squid squid;
	private LivingEntity prey;

	public MiteSquidPredationGoal(Squid squid) {
		this.squid = squid;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return !this.squid.level().isClientSide();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		long time = this.squid.level().getGameTime();
		MiteSquidPrey bridge = (MiteSquidPrey) this.squid;
		Vec3 motion = bridge.mite$getMovementVector();
		// canonical sc:211 `this.ab.nextInt(50) == 0`：概率门且每次消费一次随机（tickCount 模 50 不是同一语义）
		boolean slowTick = this.squid.getRandom().nextInt(50) == 0;
		boolean noMotion = motion.x == 0.0 && motion.y == 0.0 && motion.z == 0.0;

		if (!slowTick && bridge.mite$getCachedWater() && !noMotion) {
			return;
		}

		if (this.prey instanceof Player player && !MitePredation.isInOrAboveDeepWater(player)) {
			this.prey = null;
		}

		if (this.prey == null || !this.prey.isAlive() || this.prey.getHealth() <= 0.0F
				|| this.squid.getRandom().nextInt(10) == 0) {
			this.prey = this.findClosestPrey();
		}

		if (this.prey != null && MiteMoon.isBlueMoon(time, true)) {
			this.prey = null;
		}

		if (this.prey != null
				&& !this.hasFullWaterLine(this.prey.getX(), this.prey.getY() + this.prey.getBbHeight() * 0.5F, this.prey.getZ())
				&& !this.hasFullWaterLine(this.prey.getX(), this.prey.getBoundingBox().minY + 0.01, this.prey.getZ())
				&& !this.hasFullWaterLine(this.prey.getX(), this.prey.getBoundingBox().maxY - 0.01, this.prey.getZ())) {
			this.prey = null;
		}

		if (this.prey == null) {
			float angle = this.squid.getRandom().nextFloat() * (float) Math.PI * 2.0F;
			bridge.mite$setMovementVector(new Vec3(
					(net.minecraft.util.Mth.cos(angle) * 0.2F),
					(-0.1F + this.squid.getRandom().nextFloat() * 0.2F),
					(net.minecraft.util.Mth.sin(angle) * 0.2F)));
			((MiteSquidPrey) this.squid).mite$setPrey(null); // canonical sc:16 target 同步暴露给撞船链
			return;
		}

		Vec3 delta = new Vec3(this.prey.getX() - this.squid.getX(),
				(this.prey.getY() + this.prey.getBbHeight() * 0.5F) - (this.squid.getY() + this.squid.getBbHeight() * 0.5F),
				this.prey.getZ() - this.squid.getZ());
		double length = (float) Math.sqrt(delta.lengthSqr());
		Vec3 dir = length < 1.0E-4 ? Vec3.ZERO : new Vec3(delta.x / length, delta.y / length, delta.z / length);
		bridge.mite$setMovementVector(new Vec3((float) dir.x * 0.2F, (float) dir.y * 0.2F, (float) dir.z * 0.2F));
		((MiteSquidPrey) this.squid).mite$setPrey(this.prey);
	}

	/** R196 {@code abw.getClosestPrey(this, 16.0, true, false)}：盒内最近、满足 {@code preysUpon}。 */
	private LivingEntity findClosestPrey() {
		AABB box = this.squid.getBoundingBox().inflate(16.0);
		List<LivingEntity> candidates = this.squid.level().getEntitiesOfClass(LivingEntity.class, box,
				candidate -> candidate.isAlive() && candidate.getHealth() > 0.0F
						&& MitePredation.preysUpon(this.squid, candidate) && this.squid.getSensing().hasLineOfSight(candidate));

		LivingEntity best = null;
		double bestDistance = Double.MAX_VALUE;

		for (LivingEntity candidate : candidates) {
			float distance = (float) Math.sqrt(this.squid.distanceToSqr(candidate));

			if (distance < bestDistance) {
				bestDistance = distance;
				best = candidate;
			}
		}

		return best;
	}

	/**
	 * sc:181-207 + Raycast:588-635; no sampled cells or waterlogged substitutes.
	 *
	 * <p><b>水身份桥接（F-0493 余项）</b>：canonical 只认「满格水」——
	 * <ul>
	 *   <li>{@code sc.java:192-194}：{@code block == aqz.G}（流动水，方块 id 8）且 {@code metadata == 0 || metadata == 8}</li>
	 *   <li>{@code sc.java:195-196}：{@code block == aqz.F}（静水，方块 id 9）且 {@code metadata == 0}</li>
	 * </ul>
	 * 现代把静水/流动水合并成单一 {@code minecraft:water}，但方块状态保留了 <b>legacy level</b>：
	 * {@code reference/mc-26.3-src/net/minecraft/world/level/material/FlowingFluid.java:446-448}
	 * {@code getLegacyLevel(fs) = fs.isSource() ? 0 : 8 - min(amount,8) + (FALLING ? 8 : 0)}，且
	 * {@code WaterFluid.java:98} 正用 {@code setValue(LiquidBlock.LEVEL, getLegacyLevel(...))} 建水方块状态。
	 * 因此 {@code LiquidBlock.LEVEL} 与原版 metadata 是逐值同构：
	 * <pre>
	 * R196 静水 meta 0（水源）        ⇔ LEVEL 0（isSource）
	 * R196 流动水 meta 0（水源）      ⇔ LEVEL 0
	 * R196 流动水 meta 8（下落满格）  ⇔ LEVEL 8（FALLING 且 amount 8）
	 * R196 meta 1..7（液面 1..7 格）  ⇔ LEVEL 1..7 ⇒ 非满格，排除
	 * </pre>
	 * 这正是本条余项要求的「来源规则证明」：不是按 {@code FluidState} 自动认同，而是显式读
	 * {@code LiquidBlock.LEVEL} 并与 canonical 的 0/8 逐值比对；{@code LEVEL 8} 由
	 * {@code getLegacyLevel} 的 {@code + (FALLING ? 8 : 0)} 项保证只对应下落满格水。
	 */
	private boolean hasFullWaterLine(double x, double y, double z) {
		Level level = this.squid.level();
		Vec3 from = this.squid.position().add(0.0, this.squid.getBbHeight() * 0.5F, 0.0);
		Vec3 to = new Vec3(x, y, z);
		Vec3 delta = to.subtract(from);
		double distance = (float) Math.sqrt(delta.lengthSqr()); // ls.a(double) returns float
		Vec3 direction = distance < 1.0E-4 ? Vec3.ZERO : new Vec3(delta.x / distance, delta.y / distance, delta.z / distance);
		java.util.List<net.minecraft.core.BlockPos> coords = new java.util.ArrayList<>();
		coords.add(net.minecraft.core.BlockPos.containing(from));
		var limit = net.minecraft.core.BlockPos.containing(to);
		Vec3 cursor = from;
		while (true) {
			var cell = net.minecraft.core.BlockPos.containing(cursor);
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
				var candidate = cell.offset(dx, dy, dz);
				if (!coords.contains(candidate) && fullCubeIntercept(candidate, from, to)) coords.add(candidate);
			}
			if (cell.equals(limit) || (float) Math.sqrt(cursor.distanceToSqr(from)) > distance) break;
			cursor = cursor.add(direction);
		}
		for (var pos : coords) {
			var state = level.getBlockState(pos);
			if (!state.is(net.minecraft.world.level.block.Blocks.WATER)) return false;
			int metadata = state.getValue(net.minecraft.world.level.block.LiquidBlock.LEVEL);
			if (metadata != 0 && metadata != 8) return false;
		}
		return true;
	}

	/** asx:374-436: six closed face segments; null world means no block-specific intersection hook. */
	private static boolean fullCubeIntercept(net.minecraft.core.BlockPos cell, Vec3 origin, Vec3 limit) {
		double[] end = {limit.x, limit.y, limit.z};
		double[] delta = {origin.x - limit.x, origin.y - limit.y, origin.z - limit.z};
		double[] min = {cell.getX(), cell.getY(), cell.getZ()};
		for (int axis = 0; axis < 3; axis++) {
			if (delta[axis] * delta[axis] < 1.0E-7F) continue;
			for (int face = 0; face <= 1; face++) {
				double t = (min[axis] + face - end[axis]) / delta[axis];
				if (t < 0.0 || t > 1.0) continue;
				int a = (axis + 1) % 3, b = (axis + 2) % 3;
				double va = end[a] + delta[a] * t, vb = end[b] + delta[b] * t;
				if (va >= min[a] && va <= min[a] + 1.0 && vb >= min[b] && vb <= min[b] + 1.0) return true;
			}
		}
		return false;
	}
}