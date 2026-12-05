package com.mite.content;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/**
 * canonical {@code ql.java}`（R196「随机看向」）的 goal 载体（O-246 A.4）。
 *
 * <pre>
 * ql:7-10   构造：this.a(3) = MOVE|LOOK
 * ql:12-15  a(): nextFloat() &lt; 0.02F                 // 每扫描（3 tick）一次
 * ql:17-20  b(): this.d &gt;= 0
 * ql:22-28  c(): angle = (2π) * nextDouble(); dirX = cos, dirZ = sin; d = 20 + nextInt(20)
 * ql:30-34  e(): d--; 以 (x+dirX, y+f(), z+dirZ) 为看向点，速度 10.0F、bp()=40
 * </pre>
 *
 * <p><b>RNG 顺序（不可换）</b>：{@code nextFloat()} → 命中后 {@code nextDouble()} → 再 {@code nextInt(20)}。
 * 三者分别在 {@code canUse} / {@code start} 里，属"每扫描一次 + start 时两次"。
 */
public class MiteR196LookAroundGoal extends Goal {
	/** canonical {@code ql:14}。 */
	public static final float GATE = 0.02F;

	private final Mob mob;
	private double dirX;
	private double dirZ;
	private int ticksLeft;

	public MiteR196LookAroundGoal(Mob mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));   // canonical ql:9 `this.a(3)`
	}

	/** canonical {@code ql:12-15}。 */
	@Override
	public boolean canUse() {
		return this.mob.getRandom().nextFloat() < GATE;
	}

	/** canonical {@code ql:17-20}。 */
	@Override
	public boolean canContinueToUse() {
		return this.ticksLeft >= 0;
	}

	/** canonical {@code ql:22-28}：角度（nextDouble）→ 时长（nextInt）。 */
	@Override
	public void start() {
		double angle = (Math.PI * 2.0D) * this.mob.getRandom().nextDouble();
		this.dirX = Math.cos(angle);
		this.dirZ = Math.sin(angle);
		this.ticksLeft = 20 + this.mob.getRandom().nextInt(20);
	}

	/** canonical {@code ql:30-34}：每 tick 递减并保持看向该点（不抽随机）。 */
	@Override
	public void tick() {
		this.ticksLeft--;
		this.mob.getLookControl().setLookAt(
				this.mob.getX() + this.dirX,
				this.mob.getY() + this.mob.getEyeHeight(),
				this.mob.getZ() + this.dirZ,
				10.0F, 40.0F);
	}
}
