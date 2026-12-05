package com.mite.content;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 村民「夜间/下雨回家（走到分配的门）」目标（canonical {@code qb}，注册于 {@code ub.java:36} 优先级 2，
 * 速度 {@code 0.6F}）。
 *
 * <pre>
 * qb.a():25-46
 *   if ((!world.v() || world.isPrecipitating(true)) &amp;&amp; !world.t.g) {   // v()=isDaytime；t.g=!is_overworld
 *      if (entity.random.nextInt(50) != 0) return false;
 *      if (lastX != -1 &amp;&amp; distanceSq(lastX, y, lastZ) &lt; 4.0) return false;
 *      village = world.A.a(floor(x), floor(y), floor(z), 14);   // 半径 14
 *      if (village == null) return false;
 *      door = village.c(floor(x), floor(y), floor(z));          // 分配门（rj.c）
 *      path = entity.getNavigator().getPathToXYZ(door.x, door.y, door.z, 16);
 *      if (path == null) return false;
 *      end = path.c();
 *      return getDistanceSqFromDeltas(door.x-end.a, door.y-end.b, door.z-end.c) &lt; 2.0;
 *   } else return false;
 * qb.b():49-51  = !navigator.noPath()      // 继续直到导航结束
 * qb.c():54-62  = 若 distSq(door) &gt; 256 则先取门附近随机点(rh.a, 14, 3)再走，否则直接走 door+0.5
 * qb.d():65-69  = 记录 lastX/lastZ = 门坐标，清 door
 * </pre>
 *
 * <p><b>登记</b>：{@code world.v()} 用 {@link MiteMoon#isDaytime(Level)}（R196 {@code abw.isDaytime}：
 * adjusted 5000..19000）而非现代 {@code Level.isDaytime}；{@code qb.c()} 的 {@code distSq>256} 随机绕行分支
 * 由 {@link MiteRandomTarget#findTowards(PathfinderMob,int,int,double,double,double)}（忠实复刻 {@code rh.c}）承担。
 * <b>未游戏验证</b>（有效性受现代村民 brain 是否让出 MOVE 目标影响，登记为待实测）。
 */
public class MiteMoveIndoorsGoal extends Goal {
	/** R196 {@code ub.java:36} 的移动速度。 */
	private static final float SPEED = 0.6F;
	/** R196 {@code qb.c():57} 的路径搜索范围。 */
	private static final int PATH_RANGE = 16;
	/** R196 {@code rj.c} 的村庄检索半径（{@code qb.a():35}）。 */
	private static final int VILLAGE_RADIUS = 14;

	private final PathfinderMob mob;
	private MiteVillageRuntime.Door door;
	private int lastDoorX = -1;
	private int lastDoorZ = -1;

	public MiteMoveIndoorsGoal(PathfinderMob mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		Level level = this.mob.level();

		// qb.a():26：!world.t.g（仅主世界）。
		if (!level.dimension().equals(Level.OVERWORLD)) {
			return false;
		}

		// qb.a():26：(!v() || isPrecipitating(true)) = 夜间或正在降雨。
		if (MiteMoon.isDaytime(level) && !((double) level.getRainLevel(1.0F) > 0.2D)) {
			return false;
		}

		// qb.a():27：1/50（实体随机）。
		if (this.mob.getRandom().nextInt(50) != 0) {
			return false;
		}

		int x = net.minecraft.util.Mth.floor(this.mob.getX());
		int y = net.minecraft.util.Mth.floor(this.mob.getY());
		int z = net.minecraft.util.Mth.floor(this.mob.getZ());

		// qb.a():31：距上次的门 &lt; 4.0（平方距离）则不再前往。
		if (this.lastDoorX != -1 && squaredDistance(x, y, z, this.lastDoorX, y, this.lastDoorZ) < 4.0) {
			return false;
		}

		if (!(level instanceof ServerLevel server)) {
			return false;
		}

		MiteVillageRuntime village = MiteVillageData.get(server).manager().nearestVillage(x, y, z, VILLAGE_RADIUS);

		if (village == null) {
			return false;
		}

		MiteVillageRuntime.Door candidate = village.doorForVillager(x, y, z);

		if (candidate == null) {
			return false;
		}

		// qb.a():40-45：路径可达且终点距门 &lt; 2.0（平方）。
		int insideX = candidate.x + candidate.idx;
		int insideZ = candidate.z + candidate.idz;
		Path path = MiteNavigatorFlags.of(this.mob).findPath(new BlockPos(insideX, candidate.y, insideZ), PATH_RANGE);

		if (path == null) {
			return false;
		}

		Node end = path.getEndNode();

		if (squaredDistance(insideX, candidate.y, insideZ, end.x, end.y, end.z) >= 2.0) {
			return false;
		}

		this.door = candidate;
		return true;
	}

	/** qb.b():49-51 = {@code !navigator.noPath()}。 */
	@Override
	public boolean canContinueToUse() {
		return !this.mob.getNavigation().isDone();
	}

	/** qb.c():54-62（含 {@code distSq>256} 的 {@code rh.a} 随机绕行分支）。 */
	@Override
	public void start() {
		this.lastDoorX = -1;
		int insideX = this.door.x + this.door.idx;
		int insideZ = this.door.z + this.door.idz;
		double dx = this.mob.getX() - insideX;
		double dy = this.mob.getY() - this.door.y;
		double dz = this.mob.getZ() - insideZ;

		if (dx * dx + dy * dy + dz * dz > 256.0) {
			// qb.c():57-59：门 >16 格 → 先取门附近的随机目标点（rh.a(entity,14,3,door+0.5)，消费实体随机）。
			BlockPos detour = MiteRandomTarget.findTowards(this.mob, 14, 3,
					insideX + 0.5, this.door.y, insideZ + 0.5);

			if (detour != null) {
				this.mob.getNavigation().moveTo(detour.getX(), detour.getY(), detour.getZ(), SPEED);
				return;
			}
		}

		this.mob.getNavigation().moveTo(insideX + 0.5, this.door.y, insideZ + 0.5, SPEED);
	}

	/** qb.d():65-69。 */
	@Override
	public void stop() {
		if (this.door != null) {
			this.lastDoorX = this.door.x + this.door.idx;
			this.lastDoorZ = this.door.z + this.door.idz;
			this.door = null;
		}
	}

	private static double squaredDistance(int ax, int ay, int az, int bx, int by, int bz) {
		double dx = ax - bx;
		double dy = ay - by;
		double dz = az - bz;
		return dx * dx + dy * dy + dz * dz;
	}
}
