package com.mite.content;

import java.util.EnumSet;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.pathfinder.Path;

/**
 * 普通末影人（canonical {@code tg extends tm extends on}，旧式 AI）的追击 + 近战段。
 * 索敌（{@code tg.findPlayerToAttack:50-70}）、瞬移与搬方块由 {@code EndermanMixin#mite$r196LivingTick}
 * 承接；EndermanMixin 清空了宿主全部 goal，此前缺少以下两段 ⇒ 获得目标后只会瞬移、不走近也不打人。
 * <ul>
 *   <li>{@code on.bl:110-122}：目标存活且 hasLineOfStrike ⇒ {@code tm.a(nn,float):173-182}
 *       （{@code aC<=0 && dist<1.75F && 竖直重叠} ⇒ 有手持物才挥手；{@code aC=20}；attackEntityAsMob）。
 *       末影人手持为空（搬运方块不是手持物）⇒ 不挥手。</li>
 *   <li>{@code on.bl:129-142}：{@code !bn && j != null && getTicksExistedWithOffset() % 8 == 0} ⇒ 重取路径
 *       （path != null 才替换；max_path_length 无对应参数，登记适配近似）。</li>
 * </ul>
 * 无目标游走（{@code on.bl:143 nextInt(150)}）由 {@link MiteR196LegacyStrollGoal} 承接。
 */
public final class MiteEndermanLegacyChaseGoal extends Goal {
	private final Enderman mob;
	/** canonical {@code of.aC}（of.c 每 tick 递减）。 */
	private int attackCooldown;

	public MiteEndermanLegacyChaseGoal(Enderman mob) {
		this.mob = mob;
		// 不占 MOVE 标志：常驻 goal 若占用会永久压住优先级 5 的旧式游走。
		this.setFlags(EnumSet.noneOf(Flag.class));
	}

	@Override
	public boolean canUse() {
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		return true;
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		if (this.attackCooldown > 0) {
			this.attackCooldown--;
		}

		LivingEntity target = this.mob.getTarget();
		if (target == null || !target.isAlive()) {
			return;
		}

		// on.bl:110-122
		if (MiteAiWorld.hasLineOfStrike(this.mob, target)) {
			float dist = this.mob.distanceTo(target);
			// tm.a:173-182
			if (this.attackCooldown <= 0 && dist < 1.75F
					&& target.getBoundingBox().maxY > this.mob.getBoundingBox().minY
					&& target.getBoundingBox().minY < this.mob.getBoundingBox().maxY) {
				if (!this.mob.getMainHandItem().isEmpty()) {
					this.mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
				}
				this.attackCooldown = 20;
				if (this.mob.level() instanceof ServerLevel server) {
					this.mob.doHurtTarget(server, target);
				}
			}
		}

		// on.bl:129-142（tg 的 bJ() 未覆写 ⇒ bn=false）
		if ((this.mob.tickCount + this.mob.getId() * 47) % 8 == 0) {
			Path path = this.mob.getNavigation().createPath(target, 1);
			if (path != null) {
				this.mob.getNavigation().moveTo(path, 1.0);
			}
		}
	}
}