package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.level.Level;

/** MITE 果冻怪（R196 {@code EntityJelly}，注册名 "Jelly"，{@code nt.java:218}）。倍率 2，非酸性。 */
public class MiteJelly extends MiteGelatinousCube {
	public MiteJelly(EntityType<? extends Slime> type, Level level) {
		super(type, level);
	}

	@Override
	public EntityType<? extends Slime> getType() {
		return MiteEntities.JELLY;
	}

	/** R196 {@code EntityJelly.getAttackStrengthMultiplierForType()} = 2。 */
	@Override
	public int attackStrengthMultiplier() {
		return 2;
	}

	/** R196 {@code RenderGelatinousCube.getTextures:57} jelly → 槽 1。 */
	@Override
	public int textureSlot() {
		return 1;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return net.minecraft.world.entity.Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 16.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 4.0);
	}
}
