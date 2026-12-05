package com.mite.content;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * canonical {@code qm.java}`（R196「随机漫游」）的 goal 载体（O-246 A.3）。
 *
 * <pre>
 * qm:8-18   构造：double limit = 0.3;
 *                若 par2 * movement_speed &gt; 0.3 ⇒ par2 = 0.3 / movement_speed;   // 速度上限在**构造期**夹
 *                this.a(1) = MOVE
 * qm:22-27  a(): 若"10 tick 内被仙人掌伤害且导航空闲" ⇒ 跳过随机门；
 *                否则 nextInt(120) != 0 ⇒ false         // 每扫描（3 tick）一次
 * qm:29-32  目标点 = rh.a(this.a, 10, 7)；null ⇒ false
 * qm:34-47  村民特例：路径终点下雨 ⇒ false（端口只在村民上注册时才有意义）
 * qm:55-63  b(): !navigator.g()；c(): navigator.a(x,y,z,speed)
 * </pre>
 *
 * <p><b>节拍</b>：{@code canUse} = 每 **3 tick** 扫描一次 ⇒ 这里的 {@code nextInt(120)} 是**每扫描一次**。
 *
 * <p>仙人掌时间由 MiteCactusContactState 记录；候选使用 rh 的整格坐标、严格家域及完整 x/y/z 随机序列。
 * 非村民路径权重仍由宿主 getWalkTargetValue 提供，须与各 canonical 覆写逐一核对。
 */
public class MiteR196WanderGoal extends Goal {
	/** canonical {@code qm:9} double limit = 0.3。 */
	public static final double SPEED_LIMIT = 0.3D;

	private final PathfinderMob mob;
	private final double speed;
	private double targetX;
	private double targetY;
	private double targetZ;

	public MiteR196WanderGoal(PathfinderMob mob, double speed) {
		this.mob = mob;
		// canonical qm:10-14：par2 * movement_speed > 0.3 ⇒ par2 = 0.3 / movement_speed（构造期夹取）
		double movementSpeed = mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		double multiplied = speed * movementSpeed;
		this.speed = multiplied > SPEED_LIMIT && movementSpeed > 0.0D ? SPEED_LIMIT / movementSpeed : speed;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE));   // canonical qm:18 `this.a(1)`
	}

	/** canonical {@code qm:22-32}。 */
	@Override
	public boolean canUse() {
		long last = ((MiteCactusContactState) this.mob).mite$lastCactusDamageTick();
		long elapsed = last < 1L ? -1L : this.mob.level().getGameTime() - last;
		boolean promptedByCactus = elapsed >= 0L && elapsed < 10L && this.mob.getNavigation().isDone();
		if (!promptedByCactus && this.mob.getRandom().nextInt(120) != 0) {
			return false;
		}

		Vec3 destination = this.randomPosition();

		if (destination == null) {
			return false;
		}

		if (this.mob instanceof net.minecraft.world.entity.npc.villager.Villager) {
			// qm:38 uses an explicit 16-block search before checking the final node's rain.
			var path = this.mob.getNavigation().createPath(BlockPos.containing(destination), 0, 16);
			if (path == null) return false;
			var end = path.getEndNode();
			if (MiteAiWorld.isInRain(this.mob.level(), end.x, end.y + 1, end.z)) return false;
		}

		this.targetX = destination.x;
		this.targetY = destination.y;
		this.targetZ = destination.z;
		return true;
	}

	/** rh.c: undirected non-intensive branch; exactly 30 bounded integer draws. */
	private Vec3 randomPosition() {
		return W07R196GoalSupport.randomPosition(this.mob, 10, 7, null);
	}

	/** t.e returns float after integer subtraction and float products. */
	private float homeDistanceSquared(int x, int y, int z) {
		BlockPos home = this.mob.getHomePosition();
		float dx = home.getX() - x, dy = home.getY() - y, dz = home.getZ() - z;
		return dx * dx + dy * dy + dz * dz;
	}

	/** canonical {@code qm:56-58}。 */
	@Override
	public boolean canContinueToUse() {
		return !this.mob.getNavigation().isDone();
	}

	/** canonical {@code qm:61-63}。 */
	@Override
	public void start() {
		this.mob.getNavigation().moveTo(this.targetX, this.targetY, this.targetZ, this.speed);
	}
}
