package com.mite.content;

import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * R196 {@code EntityAIMoveToItem.java:1-67}（{@code EntityAIMovementTask} 子类）的现代等价基类。
 *
 * <p><b>只承载三件事</b>：① 刷新并判定候选物品；② 按物品求路（终点必须精确落在物品方块）；
 * ③ 维护 {@code selected_item_entity}。**移动 / 卡住阈值 / 避水开关全部沿用父类
 * {@link MiteMovementGoal}**（＝ canonical {@code EntityAIMovementTask}），本类不重写其中任何一行。
 *
 * <p>接口适配：
 * <ul>
 *   <li>{@code food_or_repair_item_pickup_cooldown}（{@code og:28}）保留在 Mob 上；食物与修复
 *       goal 只读取该共用字段，实体拾取阶段按 {@code og:628-631} 递减。世界时间推进或 goal 扫描
 *       不会消耗冷却；实体卸载时冷却也不推进。</li>
 *   <li>{@code path.d()}（{@code alf:36-38} = 节点数）→ {@code Path#getNodeCount()}。</li>
 *   <li>候选终点判定**必须坐标精确相等**（canonical {@code final.a==x && .b==y && .c==z}），
 *       不是"距离够近"。</li>
 * </ul>
 */
public abstract class MiteMoveToItemGoal extends MiteMovementGoal {
	/** canonical {@code :2} {@code public int max_path_length = 16}。 */
	public int maxPathLength = 16;

	/** canonical {@code :3} {@code item_entities}。 */
	private List<ItemEntity> itemEntities;

	/** canonical {@code :4} {@code selected_item_entity}。 */
	private ItemEntity selectedItemEntity;


	protected MiteMoveToItemGoal(PathfinderMob mob, float movementSpeed, boolean swimIfNecessary) {
		super(mob, movementSpeed, swimIfNecessary);
	}

	/** canonical {@code :10}：子类给出"附近值得考虑的物品实体"。 */
	protected abstract List<ItemEntity> getNearbyItemEntitiesOfInterest();

	/** canonical {@code :12}：子类判定"这个物品我要不要"。 */
	protected abstract boolean willPickUp(ItemStack stack);

	/** canonical og:28: goals read the same entity-owned food/repair counter. */
	protected boolean isPickupCoolingDown() {
		return ((MiteRepairPickup) this.mob).mite$getRepairPickupCooldown() > 0;
	}

	/** canonical og:652; kept as an adapter for callers sharing the entity counter. */
	protected void restartPickupCooldown() {
		restartPickupCooldown(400);
	}

	/** canonical og:652-655: food/repair 400, valuables 40. */
	protected void restartPickupCooldown(int ticks) {
		((MiteRepairPickup) this.mob).mite$setRepairPickupCooldown(ticks);
	}

	/** canonical {@code a():18-21}：刷新候选并判非空（基类**不抽 RNG**）。 */
	@Override
	public boolean canUse() {
		this.itemEntities = getNearbyItemEntitiesOfInterest();
		return !this.itemEntities.isEmpty();
	}

	/**
	 * canonical {@code getMovementPath():24-48}：遍历候选 → {@code willPickUp} → 物品方块坐标 →
	 * {@code getPathToXYZ(...,16)}；**{@code path.d() < shortest} 且路径终点坐标精确等于物品方块**才采纳。
	 */
	@Override
	protected Path getMovementPath() {
		Path selectedPath = null;
		int shortest = Integer.MAX_VALUE;

		for (ItemEntity item : this.itemEntities) {
			if (!this.willPickUp(item.getItem())) {
				continue;
			}

			int x = Mth.floor(item.getX());
			int y = Mth.floor(item.getY());
			int z = Mth.floor(item.getZ());
			Path path = MiteNavigatorFlags.of(this.mob).findPath(x, y, z, this.maxPathLength);

			// canonical `if (path != null && path.d() < shortest)` —— d() = 节点数
			if (path != null && path.getNodeCount() < shortest) {
				Node end = path.getEndNode();

				// canonical `final.a == x && final.b == y && final.c == z`（坐标精确相等）
				if (end != null && end.x == x && end.y == y && end.z == z) {
					shortest = path.getNodeCount();
					this.selectedItemEntity = item;
					selectedPath = path;
				}
			}
		}

		return selectedPath;
	}

	/** canonical {@code b():51-53}：{@code selected != null && !selected.M && super.b()}。 */
	@Override
	public boolean canContinueToUse() {
		return this.selectedItemEntity != null && !this.selectedItemEntity.isRemoved()
				&& super.canContinueToUse();
	}

	/** canonical {@code d():56-61}：{@code super.d()} + 清空两个字段。 */
	@Override
	public void stop() {
		super.stop();
		this.itemEntities = null;
		this.selectedItemEntity = null;
	}

	/** 供子类/守卫读取（canonical 的 `item_entities` 是 private，这里只读暴露）。 */
	protected List<ItemEntity> getItemEntities() {
		return this.itemEntities;
	}

	/** 供子类/守卫读取。 */
	protected ItemEntity getSelectedItemEntity() {
		return this.selectedItemEntity;
	}
}
