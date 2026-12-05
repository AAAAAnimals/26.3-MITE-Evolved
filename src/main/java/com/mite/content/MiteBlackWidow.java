package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.Level;

/** MITE 黑寡妇蜘蛛（R80）。出处：{@code EntityBlackWidowSpider}。 */
public class MiteBlackWidow extends MiteWoodSpider {
	public MiteBlackWidow(EntityType<? extends Spider> type, Level level) {
		super(type, level);
		this.xpReward = 8; // R196
	}

	@Override
	public EntityType<? extends Spider> getType() {
		return MiteEntities.BLACK_WIDOW;
	}

	/** R196 {@code EntityBlackWidowSpider}（extends {@code EntityWoodSpider}，`isBlackWidowSpider()` 分支）→ 中毒 960/0。 */
	@Override
	public boolean doHurtTarget(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity target) {
		boolean hurt = super.doHurtTarget(level, target);

		if (hurt && target instanceof net.minecraft.world.entity.LivingEntity living) {
			living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.POISON, 960, 0), this);
		}

		return hurt;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityBlackWidowSpider（extends EntityWoodSpider，无自身 az）→ 木蜘蛛 az = maxHealth 6 / movementSpeed 0.8 / attackDamage 1；
		// followRange 承 EntityArachnid:111-117 = 28。
		return Spider.createAttributes()
				.add(Attributes.MAX_HEALTH, 6.0)
				.add(Attributes.FOLLOW_RANGE, 28.0)
				.add(Attributes.MOVEMENT_SPEED, 0.8)
				.add(Attributes.ATTACK_DAMAGE, 1.0);
	}
}
