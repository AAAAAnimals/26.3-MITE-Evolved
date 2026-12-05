package com.mite.content;

import java.util.EnumSet;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;

/**
 * AI-M14：R196 烈焰人（td extends tm extends on，旧式 AI，无 tasks 表）的漫游段：
 * canonical {@code on.java:143-144} {@code !fleeing && !bn && bp == null && j == null && ab.nextInt(150) == 0 → bK()}，
 * {@code bK} = {@code on.java:256-299}（10 次采样 x/z nextInt(13)-6、y nextInt(7)-3，非 intensive，
 * 最重评分 {@code a(x,y,z)} = tm.java:185-187（经 {@link W07R196GoalSupport#walkTargetWeight}），
 * 最终 {@code q.a(this,x,y,z,10.0F,...)} 建路）。
 *
 * <p>登记（部分）：on.bl 的逐节点跟路（:157-236 含 nextInt(100) 跳帧）与 %8 目标重取路仍由现代导航/攻击 goal 承接。
 */
public final class MiteR196LegacyStrollGoal extends Goal {
	private final PathfinderMob mob;

	public MiteR196LegacyStrollGoal(PathfinderMob mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		// on.java:143：bp == null && j == null 先短路，再 nextInt(150)
		if (this.mob.getTarget() != null || !this.mob.getNavigation().isDone()) {
			return false;
		}
		if (this.mob.getRandom().nextInt(150) != 0) {
			return false;
		}
		this.bK();
		return false; // 建路后由导航推进；本 goal 不持续占用。
	}

	/** canonical on.java:256-299。 */
	private void bK() {
		float heaviest = -100.0F;
		int ex = Mth.floor(this.mob.getX());
		int ey = Mth.floor(this.mob.getY());
		int ez = Mth.floor(this.mob.getZ());
		int sx = ex, sy = ey, sz = ez;
		boolean any = false;
		for (int i = 0; i < 10; i++) {
			int x = ex + this.mob.getRandom().nextInt(13) - 6;
			int y = ey + this.mob.getRandom().nextInt(7) - 3;
			int z = ez + this.mob.getRandom().nextInt(13) - 6;
			float weight = W07R196GoalSupport.walkTargetWeight(this.mob, x, y, z);
			// on.java:277 path_entity == null（非 intensive 恒 null）|| weight > heaviest
			heaviest = weight;
			sx = x;
			sy = y;
			sz = z;
			any = true;
		}
		if (any && heaviest > -100.0F) {
			Path path = this.mob.getNavigation().createPath(sx, sy, sz, 1); // on.java:295，10.0F 上限无宿主参数
			if (path != null) {
				this.mob.getNavigation().moveTo(path, 1.0D);
			}
		}
	}
}
