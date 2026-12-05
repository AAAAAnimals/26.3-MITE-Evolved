package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.Level;

/** MITE 木蜘蛛（R48）。出处：MITE 的 {@code EntityWoodSpider}。血量 6（R94）。 */
public class MiteWoodSpider extends Spider {
	public MiteWoodSpider(EntityType<? extends Spider> type, Level level) {
		super(type, level);
	}

	@Override
	public EntityType<?> getType() {
		return MiteEntities.WOOD_SPIDER;
	}

	/** R196 {@code EntityWoodSpider.attackEntityAsMob:29-41}：**仅精确类** {@code EntityWoodSpider}
	 * （`this.getClass() == EntityWoodSpider.class`）→ 中毒 240/0；相位/黑寡妇等子类不套此分支
	 * （相位无命中效果；黑寡妇见 {@code MiteBlackWidow}）。 */
	@Override
	public boolean doHurtTarget(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity target) {
		boolean hurt = super.doHurtTarget(level, target);

		if (hurt && this.getClass() == MiteWoodSpider.class
				&& target instanceof net.minecraft.world.entity.LivingEntity living) {
			living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.POISON, 240, 0), this);
		}

		return hurt;
	}

	/** R196 {@code EntityWoodSpider.getSoundVolume:18-20} = 基类 ×0.6。 */
	@Override
	protected float getSoundVolume() {
		return super.getSoundVolume() * 0.6F;
	}

	/** R196 {@code EntityWoodSpider.getSoundPitch:23-25} = 基类 ×1.2。 */
	@Override
	public float getVoicePitch() {
		return super.getVoicePitch() * 1.2F;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 6.0)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.MOVEMENT_SPEED, 0.8)
				.add(Attributes.ATTACK_DAMAGE, 1.0);
	}

	/** EntityWoodSpider:53-55: separate from rf.d's exact-class path budget. */
	public double mite$maxTargettingRange() {
		double range = this.getAttributeValue(Attributes.FOLLOW_RANGE);
		return W07R196Light.entityBrightness(this) < 0.65F ? range : range * 0.5F; // AI-A14：子类继承（目标半径在 MiteArachnidLegacyAiGoal#targettingRange 用 instanceof）
	}

	// AI-A11：原 registerGoals（mustSee=true 的玩家目标 goal）已删除——目标改由 MiteArachnidLegacyAiGoal
	// 承接（EntityArachnid.requiresLineOfSightToTargets():252-255 = false）。

	@Override
	protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
		return new net.minecraft.world.entity.ai.navigation.WallClimberNavigation(this, level) {
			@Override
			protected net.minecraft.world.level.pathfinder.Path createPath(java.util.Set<net.minecraft.core.BlockPos> targets,
					int radiusOffset, boolean above, int reachRange, float maxPathLength) {
				float range = (float) MiteWoodSpider.this.getAttributeValue(Attributes.FOLLOW_RANGE);
				// rf.java:55 nn.isClass(EntityWoodSpider) 精确类 + d(1.0F)>0.65F（R196 亮度表）。
				if (MiteWoodSpider.this.getClass() == MiteWoodSpider.class
						&& W07R196Light.entityBrightness(MiteWoodSpider.this) > 0.65F) range *= 0.5F;
				return super.createPath(targets, radiusOffset, above, reachRange, range);
			}
		};
	}
}
