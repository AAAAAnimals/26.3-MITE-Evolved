package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.Level;

/**
 * MITE 吸血巨蝠（R196 {@code EntityGiantVampireBat extends EntityVampireBat}，注册名 "GiantVampireBat"）。
 * 体型 ×2（{@code ro.getScaleFactor:37-39} → {@code updateSize:41-44} = 1.0×1.8）；maxHealth = 3 × 2 = 6；
 * attackDamage = 1.0 × 2.0 = 2.0；音量 ×0.1×2、音调 ×0.95/2（{@code ro:46-54}）；XP 10
 * （{@code ro.getExperienceValue}）。**不进入进食冷却**（R196 {@code EntityVampireBat.n():70-72}）。
 */
public class MiteGiantVampireBat extends MiteVampireBat {
	public MiteGiantVampireBat(EntityType<? extends Bat> type, Level level) {
		super(type, level);
		this.xpReward = 10; // R196 ro.getExperienceValue(): giant vampire 10
	}

	@Override
	public EntityType<? extends Bat> getType() {
		return MiteEntities.GIANT_VAMPIRE_BAT;
	}

	/** R196 {@code ro.getSoundVolume:46-49} = super × 0.1 × scale（现代 Bat 已含 0.1 → ×2）。 */
	@Override
	protected float getSoundVolume() {
		return super.getSoundVolume() * 2.0F;
	}

	/** R196 {@code ro.getSoundPitch:51-54} = super × 0.95 / scale（现代 Bat 已含 ×0.95 → ÷2）。 */
	@Override
	public float getVoicePitch() {
		return super.getVoicePitch() / 2.0F;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityGiantVampireBat（extends EntityVampireBat，巨型）→ attackDamage = 1.0 × 2.0 = 2.0；
		// maxHealth = 3.0 × getScaleFactor() = 6（ro:37）。
		return Bat.createAttributes()
				.add(Attributes.MAX_HEALTH, 6.0)
				.add(Attributes.ATTACK_DAMAGE, 2.0);
	}
}
