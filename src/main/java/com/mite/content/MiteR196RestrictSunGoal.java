package com.mite.content;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;

/**
 * R196 {@code qp}（EntityAIRestrictSun）逐行移植。
 * <ul>
 *   <li>{@code qp.java:9-11}：{@code a instanceof tr && !avoidsSunlight() ? false : world.v()}；</li>
 *   <li>{@code qp.java:14-16}：{@code k().d(true)} = PathNavigate.setAvoidSun(true)；</li>
 *   <li>{@code qp.java:19-21}：{@code k().d(false)}。</li>
 * </ul>
 * 无 mutex（构造器未调 {@code a(int)}）。{@code tr.avoidsSunlight} 见 {@code tr.java:388-401}。
 */
public class MiteR196RestrictSunGoal extends Goal {
	private final Mob mob;

	public MiteR196RestrictSunGoal(Mob mob) {
		this.mob = mob;
	}

	/** tr.java:388-401 */
	public static boolean trAvoidsSunlight(Mob mob) {
		if (!mob.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()) return false;
		var target = mob.getTarget();
		if (target != null && !target.isRemoved() && target.getHealth() > 0.0F) {
			if (!(mob.getMainHandItem().getItem() instanceof net.minecraft.world.item.BowItem)) return false;
		}
		return true;
	}

	@Override
	public boolean canUse() {
		// qp.java:10
		if (MiteEntityIdentity.isR196Tr(this.mob) && !trAvoidsSunlight(this.mob)) return false;
		return MiteMoon.isDaytime(this.mob.level());
	}

	@Override
	public void start() {
		if (this.mob.getNavigation() instanceof GroundPathNavigation nav) nav.setAvoidSun(true); // qp.java:15
	}

	@Override
	public void stop() {
		if (this.mob.getNavigation() instanceof GroundPathNavigation nav) nav.setAvoidSun(false); // qp.java:20
	}
}
