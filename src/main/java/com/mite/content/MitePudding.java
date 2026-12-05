package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.level.Level;

/**
 * MITE 布丁怪（R196 {@code EntityPudding}，注册名 "Pudding"，{@code nt.java:221}）。倍率 4，**酸性**（{@code isAcidic()=true}）。
 * {@code isImmuneTo:37-39}（除火/熔岩/魔法/雪球外免疫）已由 {@link MiteDamageImmunity} 接线。
 */
public class MitePudding extends MiteGelatinousCube {
	public MitePudding(EntityType<? extends Slime> type, Level level) {
		super(type, level);
	}

	@Override
	public EntityType<? extends Slime> getType() {
		return MiteEntities.PUDDING;
	}

	/** R196 {@code EntityPudding.getAttackStrengthMultiplierForType()} = 4。 */
	@Override
	public int attackStrengthMultiplier() {
		return 4;
	}

	/** R196 {@code RenderGelatinousCube.getTextures:57} pudding → 槽 4。 */
	@Override
	public int textureSlot() {
		return 4;
	}

	/** R196 {@code EntityCubic.isAcidic():510-512}（Pudding 为真）。 */
	@Override
	public boolean isAcidic() {
		return true;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return net.minecraft.world.entity.Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 14.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, 3.0);
	}
}
