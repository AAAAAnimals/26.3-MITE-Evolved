package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * R196 {@code EntityAIMoveToFoodItem.java:1-48} 的现代等价（{@link MiteMoveToItemGoal} 子类）。
 *
 * <p>canonical 增量：
 * <ul>
 *   <li>{@code :5-12} 候选 = {@code getFoodItemEntitiesWithinAABBForLivingEntity(owner, E.b(16,4,16))}
 *       （`abw:4459-4470`：先取 AABB 内全部 {@code ss}，再按 {@code isFoodItem} 过滤）；</li>
 *   <li>{@code willPickUp = willEat(stack)} = {@code isFoodItem && canEat}；</li>
 *   <li>{@code a():21-41}：{@code cooldown > 0 ⇒ false} → <b>{@code nextInt(40) > 0 ⇒ false}</b>
 *       → {@code !canEat() ⇒ false} → 若 {@code owner instanceof oq}（可驯服）且已驯服且
 *       （{@code bU()} 坐着 **或** {@code getHealthFraction() > 0.5F}）⇒ false → {@code super.a()}；</li>
 *   <li>{@code b():46-48}：{@code cooldown > 0 ⇒ false}。</li>
 * </ul>
 *
 * <p>本 goal 仅决定寻路；进食发生在实体侧 {@code og.c():621-671} 对应的 Mob.aiStep 尾部。
 * 拾取距离、延迟/火焰/射线门、进食效果和共用 400 tick 冷却由 {@link MiteFoodOrRepairPickup}
 * 与实体侧 mixin 承载。goal 扫描不消耗物品，也不推进冷却。
 */
public final class MiteMoveToFoodItemGoal extends MiteMoveToItemGoal {

	public MiteMoveToFoodItemGoal(PathfinderMob mob, float movementSpeed, boolean swimIfNecessary) {
		super(mob, movementSpeed, swimIfNecessary);
	}

	/** canonical {@code rp:7} / {@code EntityGhoul:16} / {@code tw:28}：{@code new EntityAIMoveToFoodItem(this, 1.0F, true)}。 */
	public static void install(PathfinderMob mob, int priority) {
		mob.getGoalSelector().addGoal(priority, new MiteMoveToFoodItemGoal(mob, 1.0F, true));
	}

	/** canonical {@code abw.getFoodItemEntitiesWithinAABBForLivingEntity:4459-4470}（+ 端口既有的拾取门）。 */
	@Override
	protected List<ItemEntity> getNearbyItemEntitiesOfInterest() {
		double horizontal = this.maxPathLength;
		double vertical = this.maxPathLength / 4.0;
		List<ItemEntity> inRange = this.mob.level().getEntitiesOfClass(ItemEntity.class,
				this.mob.getBoundingBox().inflate(horizontal, vertical, horizontal));
		List<ItemEntity> matching = new ArrayList<>();

		for (ItemEntity item : inRange) {
			if (isFoodItem(this.mob, item.getItem())) {
				matching.add(item);
			}
		}

		return matching;
	}

	@Override
	protected boolean willPickUp(ItemStack stack) {
		return willEat(this.mob, stack);
	}

	/** canonical {@code a():21-41}（门的**顺序**即 RNG 语义）。 */
	@Override
	public boolean canUse() {
		if (isPickupCoolingDown()) {
			return false;
		}

		if (this.mob.getRandom().nextInt(40) > 0) {
			return false;
		}

		if (!canEat(this.mob)) {
			return false;
		}

		// canonical `if (owner instanceof oq) { oq t; if (t.bT() && (t.bU() || healthFraction > 0.5F)) return false; }`
		if (this.mob instanceof TamableAnimal tame && tame.isTame()
				&& (tame.isInSittingPose() || this.mob.getHealth() / this.mob.getMaxHealth() > 0.5F)) {
			return false;
		}

		return super.canUse();
	}

	/** canonical {@code b():46-48}。 */
	@Override
	public boolean canContinueToUse() {
		return isPickupCoolingDown() ? false : super.canContinueToUse();
	}


	/** canonical {@code tw:384} / {@code EntityGhoul:109} = {@code ItemMeat}；家畜 = 各自 {@code isFoodItem}。 */
	static boolean isFoodItem(Mob mob, ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}

		if (mob instanceof net.minecraft.world.entity.monster.zombie.Zombie || mob instanceof MiteGhoul) {
			return MiteGhoul.isR196Meat(stack.getItem());
		}

		if (mob instanceof Animal animal) {
			return animal.isFood(stack);
		}

		return false;
	}

	/**
	 * canonical {@code og.canEat:1308-1310} = {@code !g_() && !M && aN() > 0}；
	 * {@code rp.canEat:254-256} = {@code !bY() && b() == 0 && super.canEat()}（{@code bY}=in love，{@code b()}=growing age）；
	 * {@code EntityLivestock.willEat:404-406} = {@code hasFullHealth() && !isWell() && !isHungry() ? false : super}。
	 */
	static boolean canEat(Mob mob) {
		if (mob.isBaby() || !mob.isAlive() || mob.getHealth() <= 0.0F) {
			return false;
		}

		if (mob instanceof Animal animal) {
			if (animal.isInLove()) {
				return false;
			}

			if (animal.getAge() != 0) {
				return false;
			}
		}

		return true;
	}

	/** canonical {@code willEat:1313-1315} = {@code isFoodItem && canEat}。 */
	public static boolean willEat(Mob mob, ItemStack stack) {
		if (mob instanceof MiteLivestock livestock && MiteLivestock.isR196Livestock(mob)
				&& mob.getHealth() >= mob.getMaxHealth() && !livestock.mite$isWell() && !livestock.mite$isHungry()) {
			return false;
		}
		return isFoodItem(mob, stack) && canEat(mob);
	}
}
