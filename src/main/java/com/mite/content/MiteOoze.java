package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.level.Level;

/**
 * MITE 软泥怪（R196 {@code EntityOoze}，注册名 "Ooze"，{@code nt.java:220}）。倍率 3，**酸性**（{@code isAcidic()=true}）。
 * {@code isImmuneTo:49-51}（除熔岩/魔法/雪球外免疫）已由 {@link MiteDamageImmunity} 接线。
 */
public class MiteOoze extends MiteGelatinousCube {
	private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> MITE_CLIMBING =
			net.minecraft.network.syncher.SynchedEntityData.defineId(MiteOoze.class, net.minecraft.network.syncher.EntityDataSerializers.BYTE);
	@Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(MITE_CLIMBING, (byte)0);
	}
	@Override public boolean onClimbable() { return this.entityData.get(MITE_CLIMBING) != 0; }
	@Override public void tick() {
		super.tick();
		if (!this.level().isClientSide()) this.entityData.set(MITE_CLIMBING, (byte)(this.horizontalCollision ? 1 : 0));
	}
	public MiteOoze(EntityType<? extends Slime> type, Level level) {
		super(type, level);
	}

	@Override
	public EntityType<? extends Slime> getType() {
		return MiteEntities.OOZE;
	}

	/** R196 {@code EntityOoze.getAttackStrengthMultiplierForType()} = 3。 */
	@Override
	public int attackStrengthMultiplier() {
		return 3;
	}

	/** R196 {@code RenderGelatinousCube.getTextures:57} ooze → 槽 3。 */
	@Override
	public int textureSlot() {
		return 3;
	}

	/** R196 {@code EntityCubic.isAcidic():510-512}（Ooze 为真）。 */
	@Override
	public boolean isAcidic() {
		return true;
	}

	/** R196 {@code EntityOoze.setSize}：{@code size < 2 ? size : 2}（软泥怪体型上限 2）。 */
	@Override
	public void setSize(int size, boolean updateHealth) {
		super.setSize(Math.min(size, 2), updateHealth);
	}

	/** R196 jw.java:102: size-1 Ooze emerges with the small slime jump sound. */
	public void playEmergenceSound() {
		float pitch = ((this.getRandom().nextFloat() - this.getRandom().nextFloat()) * 0.2F + 1.0F) * 0.8F;
		this.playSound(MiteSounds.MOB_SLIME_SMALL, 0.2F, pitch);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return net.minecraft.world.entity.Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 10.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, 2.0);
	}
}
