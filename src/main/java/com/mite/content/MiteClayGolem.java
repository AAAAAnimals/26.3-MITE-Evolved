package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * MITE 黏土傀儡。出处：{@code EntityClayGolem}（{@code extends EntityEarthElemental}；`nt:230`）。
 *
 * <ul>
 *   <li>{@code az():8-12}：attackDamage 6、maxHealth 30（+ {@code EntityEarthElemental:38-44} followRange 20、speed 0.2）；</li>
 *   <li>{@code getNaturalDefense():14-16} = {@code isHardenedClay() ? 2.0F : 0.0F}（见 {@link MiteNaturalDefense}）；</li>
 *   <li>{@code isValidBlock:22-24} = 仅黏土（{@code aqz.bb}）下方；</li>
 *   <li>{@code setTypeForBlock:27-29} = {@code heated ? CLAY_HARDENED : CLAY_NORMAL}；{@code isMagma():35-37} = false；</li>
 *   <li>{@code isClay()} = true → {@code isNormalClay()} = 非硬化时成立（此时 {@code isImmuneTo} 走基类 = 不免疫）。</li>
 * </ul>
 *
 * <p>R196 名（`en_US.lang`）：{@code entity.ClayGolem.name = Earth Elemental}（原样怪名）。
 * <p><b>登记（未完成）</b>：`heat` 降温的冰冻方块计数、客户端同步（承 {@link MiteEarthElemental}）；
 * 生成权重/群系已接（`MiteWorldGen.java:125` 怪物表 clay_golem 50/1-1，canonical `acq.java:83`）。
 */
public class MiteClayGolem extends MiteEarthElemental {
	public MiteClayGolem(EntityType<? extends IronGolem> type, Level level) {
		super(type, level);
	}

	@Override
	public EntityType<? extends IronGolem> getType() {
		return MiteEntities.CLAY_GOLEM;
	}

	/** R196 {@code EntityClayGolem.isValidBlock:22-24}：仅黏土下方（多态覆盖，见基类 {@code acceptsSpawnBlockBelow}）。 */
	@Override
	public boolean acceptsSpawnBlockBelow(net.minecraft.world.level.block.Block blockBelow) {
		return blockBelow == Blocks.CLAY;
	}

	/** R196 {@code EntityClayGolem.isValidBlock:22-24}：仅黏土下方。 */
	@Override
	protected boolean isValidBlockBelow(net.minecraft.world.level.LevelAccessor level) {
		return level.getBlockState(this.blockPosition().below()).is(Blocks.CLAY);
	}

	/** R196 {@code EntityClayGolem.isMagma():35-37} = false。 */
	@Override
	public boolean isMagma() {
		return false;
	}

	/** R196 {@code EntityClayGolem.setTypeForBlock:27-29}：黏土类型固定（硬化由 {@code heat} 表达）。 */
	@Override
	public void setTypeForBlock(net.minecraft.world.level.block.Block block) {
		this.setTypeForBlock(block, false);
	}

	@Override
	protected void setTypeForBlock(net.minecraft.world.level.block.Block block, boolean heated) {
		// EntityClayGolem:24-25 changes type only, leaving heat untouched.
		this.setCanonicalType(heated ? 172 : 82);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityClayGolem.az():8-12（extends EntityEarthElemental:38-44）
		// → followRange 20、movementSpeed 0.2、attackDamage 6、maxHealth 30。
		return LivingEntity.createLivingAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.FOLLOW_RANGE, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.2)
				.add(Attributes.ATTACK_DAMAGE, 6.0);
	}
}
