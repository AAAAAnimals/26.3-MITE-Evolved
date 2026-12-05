package com.mite.content;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * AI-U11 / AI-M05（2026-11-11）：R196 {@code EntityAIWatchAnimal.java:1-249} 的端口。
 * 由 {@code EntityAnimalWatcher.java:12 c.a(1, new EntityAIWatchAnimal(this))} 以 priority 1 登记，
 * 参与 goal 仲裁（MOVE|LOOK，{@code a(3)}）。状态在 {@link MiteAnimalWatcher}。
 */
public final class MiteWatchAnimalGoal extends Goal {
	private final Mob mob;
	private final MiteAnimalWatcher w;

	public MiteWatchAnimalGoal(Mob mob, MiteAnimalWatcher watcher) {
		this.mob = mob;
		this.w = watcher;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK)); // :8 a(3)
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	/** {@code EntityAIWatchAnimal.a():11-139}。 */
	@Override
	public boolean canUse() {
		if (this.w.isHoldingItemThatPreventsDigging()) { // :12
			return false;
		}

		LivingEntity target = this.mob.getTarget(); // :17（:16 isDiggingEnabled||canSeeTarget(false) 见下）
		if (!(this.w.isDiggingEnabled() || target != null && this.mob.getSensing().hasLineOfSight(target))) {
			return false;
		}

		if (target == null) {
			return false;
		}

		int ax = this.mob.getBlockX(); // :22-26
		int ay = this.mob.getBlockY();
		int az = this.mob.getBlockZ();
		int tx = target.getBlockX();
		int ty = target.getBlockY();
		int tz = target.getBlockZ();
		if (ax == tx && ay == ty && az == tz) {
			return false;
		}

		if (this.w.isDestroyingBlock // :28-31
				&& this.w.canDestroyBlock(this.w.destroyBlockX, this.w.destroyBlockY, this.w.destroyBlockZ, true)) {
			return true;
		}

		if (!this.w.isDestroyingBlock && this.mob.getRandom().nextInt(20) != 0) { // :33
			return false;
		}

		float dist = this.mob.distanceTo(target); // :38
		if (dist > 16.0F) { // :39
			return false;
		}

		if (dist * dist > 2.0F) { // :43-54 目标脚下柱
			int footT = Mth.floor(target.getY() + 1.0E-4F);
			for (int y = footT - 1; y >= this.w.footBlockPosY(); y--) {
				if (this.w.setBlockToDig(tx, y, tz, true)) {
					return true;
				}
			}
		}

		if (dist > 8.0F) { // :56
			return false;
		}

		Vec3 highEye = new Vec3(this.mob.getX(), this.mob.getEyeY() + 1.0, this.mob.getZ());
		boolean canSee = MiteAiWorld.isAirOrPassableBlock(this.mob.level(), Mth.floor(highEye.x), Mth.floor(highEye.y), Mth.floor(highEye.z), false)
				&& MiteRaycast.forPhysicalReach(this.mob.level(), highEye, target.getEyePosition()) == null; // :61-67
		float maxDist = canSee ? 8.0F : (MiteFrenzy.isFrenzied(this.mob) ? 6.0F : 4.0F);
		if (dist > maxDist) {
			return false;
		}

		this.mob.getNavigation().createPath(target, 0); // :69 getPathToEntityLiving(target,16)（结果丢弃）
		if (!this.mob.getNavigation().isDone()) { // :70-72
			return false;
		}

		if (MiteAiWorld.hasLineOfStrikeAndTargetIsWithinStrikingDistance(this.mob, target)) { // :74
			return false;
		}

		Level level = this.mob.level();
		Vec3 eye = this.w.eyePosForBlockDestroying();
		Vec3 center = MiteAnimalWatcher.targetEntityCenterPosForBlockDestroying(target);
		boolean targetPlayer = target instanceof Player;

		// :78-95 eye → center+1（目标头上一格可通过时）
		if (MiteAiWorld.isAirOrPassableBlock(level, tx, Mth.floor(target.getEyeY()) + 1, tz, false)
				&& this.tryRay(eye, center.add(0.0, 1.0, 0.0), true, targetPlayer)) {
			return true;
		}

		// :97-112 eye → center
		if (this.tryRay(eye, center, true, targetPlayer)) {
			return true;
		}

		// :114-131 leg → center，直接命中方块，check=false，要求上方可通过或会坠落
		MiteRaycastCollision rc = MiteRaycast.forPhysicalReach(level, this.w.attackerLegPosForBlockDestroying(), center);
		if (rc != null && !rc.isEntity() && rc.blockHit() != null) {
			BlockPos p = rc.blockHit();
			BlockState st = level.getBlockState(p);
			if ((MiteAiWorld.isAirOrPassableBlock(level, p.getX(), p.getY() + 1, p.getZ(), false) || this.w.blockWillFall(p.getX(), p.getY() + 1, p.getZ()))
					&& (!MiteAiWorld.isRestrictedBlock(st) || MiteAiWorld.isHoldingAnEffectiveTool(this.mob, st) || targetPlayer)
					&& this.w.setBlockToDig(p.getX(), p.getY(), p.getZ(), false)) {
				return true;
			}
		}

		return false;
	}

	private boolean tryRay(Vec3 from, Vec3 to, boolean check, boolean targetPlayer) {
		MiteRaycastCollision rc = MiteRaycast.forPhysicalReach(this.mob.level(), from, to);
		if (rc == null || rc.isEntity() || rc.blockHit() == null) {
			return false;
		}

		BlockPos p = rc.blockHit();
		BlockState st = this.mob.level().getBlockState(p);
		if (MiteAiWorld.isRestrictedBlock(st) && !MiteAiWorld.isHoldingAnEffectiveTool(this.mob, st) && !targetPlayer) {
			return false;
		}
		// EntityAIWatchAnimal:88-96/108-116: include the block above the hit,
		// then probe down to the attacker's feet through the normal dig checks.
		for (int y = p.getY() + 1; y >= this.w.footBlockPosY(); y--) {
			if (this.w.setBlockToDig(p.getX(), y, p.getZ(), check)) {
				return true;
			}
		}
		return false;
	}

	/** {@code :145-162}。 */
	private boolean couldGetCloserByPathing() {
		LivingEntity target = this.mob.getTarget();
		if (target == null) {
			return false;
		}

		double dx = this.mob.getX() - target.getX();
		double dy = this.mob.getY() - target.getY();
		double dz = this.mob.getZ() - target.getZ();
		double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
		Path path = this.mob.getNavigation().createPath(target, 0);
		if (path == null) {
			return false;
		}

		Node n = path.getEndNode();
		if (n == null) {
			return false;
		}

		double fx = n.x + 0.5F - target.getX();
		double fy = n.y - target.getY();
		double fz = n.z + 0.5F - target.getZ();
		return Math.sqrt(fx * fx + fy * fy + fz * fz) < distance - 2.0;
	}

	/** {@code :164-182}。 */
	private boolean couldHitTargetByPathing() {
		LivingEntity target = this.mob.getTarget();
		Path path = this.mob.getNavigation().createPath(target, 0);
		if (path == null || path.getEndNode() == null) {
			return false;
		}

		Node n = path.getEndNode();
		double x = n.x + 0.5F;
		double y = n.y;
		double z = n.z + 0.5F;
		double fx = x - target.getX();
		double fy = y - target.getY();
		double fz = z - target.getZ();
		if ((float) Math.sqrt(fx * fx + fy * fy + fz * fz) > 1.0F) {
			return false;
		}

		return MiteRaycast.forPhysicalReach(this.mob.level(), new Vec3(x, y, z),
				MiteAnimalWatcher.targetEntityCenterPosForBlockDestroying(target)) == null;
	}

	/** {@code c():185-187}。 */
	@Override
	public void start() {
		this.w.isDestroyingBlock = true;
	}

	/** {@code b():190-225}。 */
	@Override
	public boolean canContinueToUse() {
		if (this.w.isHoldingItemThatPreventsDigging()) { // :191
			return false;
		}

		MiteMeleeAttackGoal ai = MiteAnimalWatcher.meleeTask(this.mob); // :195-205
		if (ai != null) {
			ai.mite$decrementCooldown();
			if (ai.mite$canStrikeTargetNow()) {
				ai.tick();
				return false;
			}
		}

		if (this.w.destroyPauseTicks > 0) { // :207-208
			return this.w.destroyPauseTicks != 1 || !this.couldGetCloserByPathing();
		}

		if (!this.w.isDestroyingBlock) { // :209
			return false;
		}

		if (!this.w.canDestroyBlock(this.w.destroyBlockX, this.w.destroyBlockY, this.w.destroyBlockZ, true)) { // :211
			return false;
		}

		LivingEntity target = this.mob.getTarget(); // :216-224
		if (target == null) {
			return false;
		}

		if (this.mob.getBlockX() == target.getBlockX() && this.mob.getBlockY() == target.getBlockY()
				&& this.mob.getBlockZ() == target.getBlockZ()) {
			return false;
		}

		int offsetTicks = this.mob.tickCount + this.mob.getId() * 47; // nn.java:308-310
		return offsetTicks % 10 != 0 || !this.couldHitTargetByPathing();
	}

	/** {@code e():229-244}。 */
	@Override
	public void tick() {
		if (this.w.destroyPauseTicks > 0) {
			this.w.destroyPauseTicks--;
			return;
		}

		if (this.w.destroyBlockCooloff == 10) {
			this.w.swingArm();
		}

		if (--this.w.destroyBlockCooloff <= 0) {
			this.w.destroyBlockCooloff = this.w.getCooloffForBlock();
			this.w.partiallyDestroyBlock();
		}
	}

	/** {@code d():246-248}。 */
	@Override
	public void stop() {
		this.w.cancelBlockDestruction();
	}
}
