package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.level.Level;

/** MITE 远古蠹虫（R154）。出处：{@code EntityHoarySilverfish}。 */
public class MiteHoarySilverfish extends MiteSilverfish {
	public MiteHoarySilverfish(EntityType<? extends Silverfish> type, Level level) {
		super(type, level);
	}

	@Override
	public EntityType<? extends Silverfish> getType() {
		return MiteEntities.HOARY_SILVERFISH;
	}

	/** R196 {@code tq.attackEntityAsMob:80-93}（{@code isHoarySilverfish()} 分支）→ 缓慢 50/5。 */
	@Override
	public boolean doHurtTarget(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity target) {
		boolean hurt = super.doHurtTarget(level, target);

		// tq.attackEntityAsMob:83-90：result 非空、未摧毁、且 entityLostHealth ⇒ 缓慢 50/5（ni.d.H）。
		if (target instanceof net.minecraft.world.entity.LivingEntity living) {
			R196HurtObservation.Observation observation = R196HurtObservation.take(living);
			if (hurt && observation != null && !observation.entityWasDestroyed() && observation.entityLostHealth()) {
				living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
						net.minecraft.world.effect.MobEffects.SLOWNESS, 50, 5), this);
			}
		}

		return hurt;
	}




	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityHoarySilverfish（extends tq）：tq.az:10-15 = maxHealth 8 / movementSpeed 0.6 / attackDamage 3；followRange 32（tm:237-240）。
		return Silverfish.createAttributes()
				.add(Attributes.MOVEMENT_SPEED, 0.6)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}
}
