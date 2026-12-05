package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * R196 {@code EntityAIMoveToRepairItem.java:1-35} 的现代等价（{@link MiteMoveToItemGoal} 子类）。
 *
 * <p>canonical 增量：
 * <ul>
 *   <li>{@code :5-12} 候选 = {@code getRepairItemEntitiesWithinAABBForLivingEntity(owner, E.b(16, 4, 16))}
 *       —— 端口用 {@code getBoundingBox().inflate(16, 4, 16)}（GM 已批：canonical 就是"以 AABB 为基 expand"）；</li>
 *   <li>{@code :15-19} {@code willPickUp = isRepairItem(stack)}；</li>
 *   <li>{@code a():21-30}：{@code cooldown > 0 ⇒ false} → <b>{@code nextInt(40) > 0 ⇒ false}</b>
 *       → {@code healthFraction >= 1.0F ⇒ false} → {@code super.a()}；</li>
 *   <li>{@code b():33-35}：{@code cooldown > 0 ⇒ false}，否则 {@code super.b()}。</li>
 * </ul>
 *
 * <p><b>RNG 事实</b>：`nextInt(40)` 在 cooldown 为 0 时先于健康与候选物品门抽取，
 * 即使没有合适物品也保留该随机调用（见 {@link #canUse}）。
 */
public final class MiteMoveToRepairItemGoal extends MiteMoveToItemGoal {

	public MiteMoveToRepairItemGoal(PathfinderMob mob, float movementSpeed, boolean swimIfNecessary) {
		super(mob, movementSpeed, swimIfNecessary);
	}

	/** canonical {@code sb:13} / {@code tr:21}：{@code new EntityAIMoveToRepairItem(this, 1.0F, true)}。 */
	public static void install(PathfinderMob mob, int priority) {
		mob.getGoalSelector().addGoal(priority, new MiteMoveToRepairItemGoal(mob, 1.0F, true));
	}

	/**
	 * canonical {@code abw.getRepairItemEntitiesWithinAABBForLivingEntity:4472-4484}：
	 * AABB 内全部 {@code ItemEntity}，再按 {@code isRepairItem} 过滤（顺序 = 世界返回顺序）。
	 */
	@Override
	protected List<ItemEntity> getNearbyItemEntitiesOfInterest() {
		double horizontal = this.maxPathLength;
		double vertical = this.maxPathLength / 4.0;
		List<ItemEntity> inRange = this.mob.level().getEntitiesOfClass(ItemEntity.class,
				this.mob.getBoundingBox().inflate(horizontal, vertical, horizontal));
		List<ItemEntity> matching = new ArrayList<>();

		for (ItemEntity item : inRange) {
			if (isRepairItem(this.mob, item.getItem())) {
				matching.add(item);
			}
		}

		return matching;
	}

	@Override
	protected boolean willPickUp(ItemStack stack) {
		return isRepairItem(this.mob, stack);
	}

	/**
	 * canonical {@code og:1304} 基类 false；{@code sb:109-111} 雪傀儡识别雪球，
	 * {@code tr:335-337} 骷髅识别骨头。寻路与实际拾取必须使用相同的实体分派。
	 */
	static boolean isRepairItem(Mob mob, ItemStack stack) {
		return MiteRepairPickup.isRepairItem(mob, stack);
	}

	/** canonical {@code a():21-30}（门的**顺序**即 RNG 语义）。 */
	@Override
	public boolean canUse() {
		if (isPickupCoolingDown()) {
			return false;
		}

		if (this.mob.getRandom().nextInt(40) > 0) {
			return false;
		}

		if (this.mob.getHealth() / this.mob.getMaxHealth() >= 1.0F) {
			return false;
		}

		return super.canUse();
	}

	/** canonical {@code b():33-35}。 */
	@Override
	public boolean canContinueToUse() {
		return isPickupCoolingDown() ? false : super.canContinueToUse();
	}
}
