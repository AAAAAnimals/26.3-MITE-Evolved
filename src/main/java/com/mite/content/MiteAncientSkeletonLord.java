package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.level.Level;

/**
 * MITE 远古骷髅领主（R176）。出处：{@code EntityAncientBoneLord}（{@code extends EntityBoneLord}）。
 *
 * <ul>
 *   <li>{@code az():13-18}：followRange 40、movementSpeed 0.27、attackDamage 8、maxHealth 24；</li>
 *   <li>{@code getExperienceValue():41-42} = {@code super × 2}（{@code EntityBoneLord} 的 5×3 → 共 30）；</li>
 *   <li>召唤逻辑继承 {@link MiteSkeletonLord}（R196 同继承 {@code EntityBoneLord}）。</li>
 * </ul>
 */
public class MiteAncientSkeletonLord extends MiteSkeletonLord {
	public MiteAncientSkeletonLord(EntityType<? extends Skeleton> type, Level level) {
		super(type, level);
		this.xpReward = 30; // R196 getExperienceValue() = 5 × 3（bone lord）× 2（ancient）
	}

	@Override
	public EntityType<? extends Skeleton> getType() {
		return MiteEntities.ANCIENT_SKELETON_LORD;
	}

	/** R196 {@code EntityBoneLord.getTroopClass:69-71}：远古领主召唤 {@code EntityLongdead}（端口 {@link MiteLongdead}）。 */
	@Override
	protected EntityType<? extends Skeleton> mite$troopType() {
		return MiteEntities.LONGDEAD;
	}

	/** R196 {@code EntityAncientBoneLord.addRandomWeapon:20-30}：远古金属剑 2 / 战斧 1 / 战锤 1（无天数门）。 */
	@Override
	protected void mite$addBoneLordEquipment(net.minecraft.util.RandomSource random) {
		List<net.minecraft.world.item.Item> items = new ArrayList<>();
		List<Integer> weights = new ArrayList<>();
		items.add(mite$item("mite:ancient_metal_sword"));
		weights.add(2);
		items.add(mite$item("mite:ancient_metal_battleaxe"));
		weights.add(1);
		items.add(mite$item("mite:ancient_metal_warhammer"));
		weights.add(1);

		mite$pickWeapon(random, items, weights);
		mite$setArmor("ancient_metal");
	}

	public static AttributeSupplier.Builder createAttributes() {
		// R196 EntityAncientBoneLord.az():13-18（extends EntityBoneLord）：followRange 40、movementSpeed 0.27、attackDamage 8、maxHealth 24。
		return Skeleton.createAttributes()
				.add(Attributes.MAX_HEALTH, 24.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.ATTACK_DAMAGE, 8.0);
	}
}
