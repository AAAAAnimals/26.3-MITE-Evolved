package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.level.Level;

/** MITE 血块怪（R196 {@code EntityBlob}，注册名 "Blob"，{@code nt.java:219}）。倍率 3，非酸性。 */
public class MiteBlob extends MiteGelatinousCube {
	public MiteBlob(EntityType<? extends Slime> type, Level level) {
		super(type, level);
	}

	@Override
	public EntityType<? extends Slime> getType() {
		return MiteEntities.BLOB;
	}

	/** R196 {@code EntityBlob.getAttackStrengthMultiplierForType()} = 3。 */
	@Override
	public int attackStrengthMultiplier() {
		return 3;
	}

	/** R196 {@code RenderGelatinousCube.getTextures:57} blob → 槽 2。 */
	@Override
	public int textureSlot() {
		return 2;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return net.minecraft.world.entity.Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 12.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, 3.0);
	}
}
