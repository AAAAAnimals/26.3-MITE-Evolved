package com.mite.content;

import net.minecraft.world.entity.DropChances;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;

/**
 * MITE 亡骨（R196 {@code EntityLongdead extends tr}，注册名 "Longdead"，{@code nt.java:222}）。
 * 地下世界（Underworld）与 {@code aci} 生成替代使用；与地上 {@code tr}（普通骷髅，6 生命）不同。
 *
 * <ul>
 *   <li>{@code az():43-48}（{@code isGuardian()=false}）：followRange 40、maxHealth 12、movementSpeed 0.29、attackDamage 6。</li>
 *   <li>{@code getExperienceValue:48} = 5 × 3 = 15（守卫 ×5 = 25）。</li>
 *   <li>{@code addRandomWeapon:50-52} + {@code addRandomEquipment:55-61}（远古金属弓/剑 + 链甲四件套）
 *       由 {@code R196LongdeadEquipmentMixin} 施加。</li>
 *   <li>{@code getNaturalDefense:43-45} = +1（守卫 +2，见 {@link MiteNaturalDefense}）。</li>
 *   <li>构造期 {@code this.e[i] *= 0.25F}（护甲掉落概率 ×0.25）由装备 mixin 施加。</li>
 * </ul>
 */
public class MiteLongdead extends Skeleton {
	public MiteLongdead(EntityType<? extends Skeleton> type, Level level) {
		super(type, level);
		this.xpReward = 15; // R196 EntityLongdead:48 = 5 × 3
		this.initializeArmorDropChances();
	}

	private void initializeArmorDropChances() {
		float chance = DropChances.DEFAULT_EQUIPMENT_DROP_CHANCE * 0.25F;
		this.setDropChance(EquipmentSlot.FEET, chance);
		this.setDropChance(EquipmentSlot.LEGS, chance);
		this.setDropChance(EquipmentSlot.CHEST, chance);
		this.setDropChance(EquipmentSlot.HEAD, chance);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		// R196 only replaces the constructor values when the saved chances exist.
		if (input.child(TAG_DROP_CHANCES).isEmpty()) {
			this.initializeArmorDropChances();
		}
	}

	@Override
	public EntityType<? extends Skeleton> getType() {
		return MiteEntities.LONGDEAD;
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityLongdead.az():43-48（isGuardian()=false）：followRange 40、maxHealth 12、
		// movementSpeed 0.29、attackDamage 6；无护甲属性 → ARMOR 0。
		return Skeleton.createAttributes()
				.add(Attributes.MAX_HEALTH, 12.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.ARMOR, 0.0);
	}
}
