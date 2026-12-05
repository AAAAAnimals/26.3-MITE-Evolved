package com.mite.content;

import java.util.Comparator;
import java.util.List;

import net.minecraft.world.phys.Vec3;

/**
 * R196 射线命中排序/选择（canonical {@code Raycast.compare:373-379} + {@code getShortestRaycastCollision:531-...}）
 * ——工单 #40 步骤 ③ 排序部分。
 *
 * <pre>
 * compare(a, b)：按 {@code origin.d(rc.position_hit)}（起点到命中点距离）升序；
 * getShortestRaycastCollision(rc[])：取 {@code getDistanceFromOriginToCollisionPoint()} 最小者（null 跳过）。
 * </pre>
 */
public final class MiteRaycastSorting {
	private MiteRaycastSorting() {
	}

	/** canonical {@code Raycast.compare}（按起点→命中点距离升序）。 */
	public static int compare(Vec3 origin, MiteRaycastCollision a, MiteRaycastCollision b) {
		double distanceA = a.distanceFromOriginToCollisionPoint(origin);
		double distanceB = b.distanceFromOriginToCollisionPoint(origin);
		return Double.compare(distanceA, distanceB);
	}

	/** canonical {@code getShortestRaycastCollision}。 */
	public static MiteRaycastCollision shortest(Vec3 origin, List<MiteRaycastCollision> collisions) {
		MiteRaycastCollision shortest = null;
		double shortestDistance = 0.0;

		for (MiteRaycastCollision collision : collisions) {
			if (collision == null) {
				continue;
			}

			double distance = collision.distanceFromOriginToCollisionPoint(origin);

			if (shortest == null || distance < shortestDistance) {
				shortest = collision;
				shortestDistance = distance;
			}
		}

		return shortest;
	}

	/** canonical 排序用的 {@link Comparator}（{@code performVsEntities} 的 {@code Collections.sort(..., this)}）。 */
	public static Comparator<MiteRaycastCollision> comparator(Vec3 origin) {
		return (a, b) -> compare(origin, a, b);
	}
}
