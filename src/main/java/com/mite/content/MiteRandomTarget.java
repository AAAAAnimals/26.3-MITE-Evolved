package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.PathfinderMob;

/**
 * R196 随机目标点 {@code rh.c(entity, horizontalRange, verticalRange, direction)}（{@code rh.a(entity,14,3,target)}
 * 即 {@code rh.c(..., dir = target - entity)}）的**忠实**实现 —— {@code rh.java:13-72}。
 *
 * <p>供村民「夜间回家」{@code qb.c():57-58} 在门距离 >16 格时的绕行目标点使用（会消费**实体随机**）。
 *
 * <pre>
 * rh.c: attempts = 10（intensive_search 硬编码 false，不做 64 次/双倍范围）
 *   direction = target - entity（double；本端口由 findTowards 以 (tx,ty,tz) 现算）
 *   home_restricted = entity.bS()  (br != -1)                 -> 现代 hasHome()
 *   near_home = home_restricted &amp;&amp; home.distSq(entity) + 4.0 &lt; (radius + horizontal)²
 *   bestWeight = -100.0F; for i in 0..9:
 *      x = rnd.nextInt(2h+1) - h; y = rnd.nextInt(2v+1) - v; z = rnd.nextInt(2h+1) - h   // 顺序 x,y,z
 *      if (x*dir.x + z*dir.z &gt;= 0.0) {                       // 只取朝目标方向的候选
 *         x += ex; y += ey; z += ez;
 *         if (!near_home || entity.b(x,y,z)) {                 // b() = 现代 isWithinHome（br==-1 → true）
 *            weight = entity.a(x,y,z);                         // 村民 = isInRain(x,y+1,z) ? -1.0F : 0.0F
 *            if (weight &gt; bestWeight) { bestWeight = weight; best = (x,y,z); }
 *         }
 *      }
 *   return bestWeight &gt; -100.0F ? world.V().a(best) : null     // V().a() 仅包装坐标（不查高度图）
 * </pre>
 *
 * <p><b>登记（近似）</b>：①{@code entity.a(x,y,z)} 的 R196 定义是 `{@code on.a = 0.0F}`，村民覆写为
 * {@code isInRain(x, y+1, z) ? -1.0F : super}（{@code ub:543-545}）；端口直接按该覆写实现（现代
 * {@code PathfinderMob.getWalkTargetValue} 语义不同，故**不用**它）。②{@code isInRain} 用
 * {@link MiteAiWorld#isInRain(net.minecraft.world.level.Level,int,int,int)}（已登记的现代适配）。
 * ③R196 `b(x,y,z)` 为严格 `&lt;`；端口手工按 `getHomePosition()/getHomeRadius()` 复算以保严格性
 * （现代 {@code isWithinHome} 的边界可能为 `&lt;=`）。
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteRandomTarget {
	private MiteRandomTarget() {}

	/** R196 {@code rh.a(entity, horizontalRange, verticalRange, target)}。 */
	public static BlockPos findTowards(PathfinderMob mob, int horizontalRange, int verticalRange,
			double targetX, double targetY, double targetZ) {
		RandomSource random = mob.getRandom();
		int ex = Mth.floor(mob.getX());
		int ey = Mth.floor(mob.getY());
		int ez = Mth.floor(mob.getZ());

		double dirX = targetX - mob.getX();
		double dirZ = targetZ - mob.getZ();

		boolean nearHome = false;

		if (mob.hasHome()) {
			BlockPos home = mob.getHomePosition();
			double homeDistSq = squaredDistance(home.getX(), home.getY(), home.getZ(), ex, ey, ez) + 4.0;
			double reach = mob.getHomeRadius() + horizontalRange;
			nearHome = homeDistSq < reach * reach;
		}

		int bestX = ex;
		int bestY = ey;
		int bestZ = ez;
		float bestWeight = -100.0F;

		for (int attempt = 0; attempt < 10; attempt++) {
			int x = random.nextInt(2 * horizontalRange + 1) - horizontalRange;
			int y = random.nextInt(2 * verticalRange + 1) - verticalRange;
			int z = random.nextInt(2 * horizontalRange + 1) - horizontalRange;

			// rh.c: 只接受朝目标方向的候选（方向向量的 x/z 分量）。
			if (x * dirX + z * dirZ < 0.0) {
				continue;
			}

			x += ex;
			y += ey;
			z += ez;

			// b(x,y,z)：无 home → true；否则严格平方距离 < 半径²。
			if (nearHome && !isWithinHomeStrict(mob, x, y, z)) {
				continue;
			}

			// ub:543-545：村民的 getBlockPathWeight。
			float weight = MiteAiWorld.isInRain(mob.level(), x, y + 1, z) ? -1.0F : 0.0F;

			if (weight > bestWeight) {
				bestWeight = weight;
				bestX = x;
				bestY = y;
				bestZ = z;
			}
		}

		return bestWeight > -100.0F ? new BlockPos(bestX, bestY, bestZ) : null;
	}

	private static boolean isWithinHomeStrict(PathfinderMob mob, int x, int y, int z) {
		if (!mob.hasHome()) {
			return true;
		}

		BlockPos home = mob.getHomePosition();
		int radius = mob.getHomeRadius();
		return squaredDistance(home.getX(), home.getY(), home.getZ(), x, y, z) < (double) radius * radius;
	}

	private static double squaredDistance(int ax, int ay, int az, int bx, int by, int bz) {
		double dx = ax - bx;
		double dy = ay - by;
		double dz = az - bz;
		return dx * dx + dy * dy + dz * dz;
	}
}
