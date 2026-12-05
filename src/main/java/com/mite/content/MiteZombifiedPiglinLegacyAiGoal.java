package com.mite.content;

import java.util.EnumSet;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

/**
 * 僵尸猪人旧 AI（{@code tn.bf():24-26}=false ⇒ {@code of.java:2077-2087} 每 tick 只跑
 * {@code on.bl():28-254}，不跑任何 EntityAITask）。
 *
 * <p>攻击走 {@code tm.a:173-182}（碰撞 1.75 + 垂直重叠，持物才挥臂，aC=20）。
 * 索敌走 {@code tn.findPlayerToAttack:68-80}（{@code bs<1} 半径 /4 后 {@code c(target)} 锁定 400+nextInt(400)）
 * + {@code abw.getClosestVulnerablePlayer:4945-4982}（潜行 ×0.8、隐身 ×0.7×护甲覆盖，严格需视线）。
 * 受击设目标走 {@code tm.attackEntityFrom:23-31}，由 {@code R196ZombifiedPiglinTargetingMixin.hurtServer} 承载。
 * 亡灵不逃跑（{@code of.considerFleeing:2487-2496} 的 {@code !aM()} 门）。
 *
 * <p>金物拾取：{@code on.bl:79-109} 寻路段由本 goal 承载；实际拾取 {@code og.c():645-666}
 * （addContainedItem、冷却 40、despawn -2400）由 {@code R196MobRepairPickupMixin} 的猪人分支承载。
 */
public class MiteZombifiedPiglinLegacyAiGoal extends Goal {
	private final ZombifiedPiglin mob;
	/** canonical {@code on.bp}。 */
	private Path path;
	/** canonical {@code of.aC}。 */
	private int attackCooldown;
	/** canonical {@code on.target_entity_item}。 */
	private ItemEntity targetEntityItem;

	public MiteZombifiedPiglinLegacyAiGoal(ZombifiedPiglin mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP, Flag.TARGET));
	}

	@Override public boolean canUse() { return !this.mob.level().isClientSide(); }
	@Override public boolean canContinueToUse() { return this.canUse(); }
	@Override public boolean requiresUpdateEveryTick() { return true; }
	@Override public void tick() { this.bl(); }

	private void bl() {
		if (this.attackCooldown > 0) this.attackCooldown--; // of.l_():210-213 aC 递减在 AI 之前
		float range = Math.min(W07R196GoalSupport.maxTargettingRange(this.mob), 24.0F); // on:36-40
		int ticks = this.mob.tickCount + this.mob.getId() * 47; // on:58 getTicksExistedWithOffset
		if (this.targetEntityItem != null && this.targetEntityItem.isRemoved()) { // on:59-61
			this.targetEntityItem = null;
		}

		LivingEntity j = this.mob.getTarget();
		if (j != null && (j.isRemoved() || j.getHealth() <= 0.0F)) { // on:64-66
			this.setTarget(null);
			j = null;
		}
		if (j == null) {
			if (ticks % 10 == 0) { // on:69-71
				j = this.findPlayerToAttack(range);
				this.setTarget(j);
			}
			if (j != null) { // on:73-74
				this.path = this.mob.getNavigation().createPath(j, 1);
			} else {
				// on:75-77：findNonPlayerToAttack 默认 null（tn 不覆写），但仍消耗 nextFloat。
				this.mob.getRandom().nextFloat();
			}
			// on:79-109：无目标时每 20 tick 寻找金物（tn.findTargetEntityItem:83-91）并建路。
			if (j == null
					&& (this.targetEntityItem == null || this.targetEntityItem.isRemoved()
							|| this.path == null || this.path.isDone())
					&& ((MiteRepairPickup) this.mob).mite$getRepairPickupCooldown() == 0
					&& ticks % 20 == 0) {
				this.targetEntityItem = this.findTargetEntityItem(range * 0.75F);
				if (this.targetEntityItem != null) {
					float maxPathLength = Math.min(this.targetEntityItem.distanceTo(this.mob) * 2.0F, range * 0.75F);
					if (maxPathLength < 4.0F) maxPathLength = 4.0F; // on:86-88
					if (ticks % 100 == 0) maxPathLength = range * 0.75F; // on:90-92
					// on:98-107 q.a(this, item, max, ...)：q.a(entity) 取实体所在方块为终点；reach 0 精确到达。
					this.path = this.mob.getNavigation().createPath(
							this.targetEntityItem.blockPosition(), 0, (int) maxPathLength);
				}
			}
		} else if (j.isAlive()) { // on:110-122
			if (MiteAiWorld.hasLineOfStrike(this.mob, j)) {
				this.attack(j, j.distanceTo(this.mob));
			}
		} else { // on:123-125
			this.setTarget(null);
			j = null;
		}
		j = this.mob.getTarget();

		// on:129-151 重路/游走
		if (j != null && ticks % 8 == 0) {
			Path refreshed = this.mob.getNavigation().createPath(j, 1); // on:130-142
			if (refreshed != null) this.path = refreshed;
		} else if (this.path == null && j == null && this.mob.getRandom().nextInt(150) == 0) {
			this.bK(); // on:143-144
		}

		// on:153-253 跟路
		boolean inWater = this.mob.isInWater();
		boolean inLava = this.mob.isInLava();
		boolean followPath = this.path != null && this.mob.getRandom().nextInt(100) > 0;
		if (followPath && this.path.isDone() && j == null) {
			// on:179-189: the host advances its navigation node separately from this goal.
			ItemEntity item = this.targetEntityItem;
			if (item != null && !item.isRemoved() && item.distanceTo(this.mob) <= 4.0F
					&& (!this.mob.getBoundingBox().inflate(1.0, 0.25, 1.0).intersects(item.getBoundingBox())
							|| !MiteRaycast.canRaycastToEntity(this.mob.level(), item.getBoundingBox().getCenter(), this.mob))) {
				this.path = this.mob.getNavigation().createPath(item.blockPosition(), 0, 4);
				if (this.path != null) this.mob.getNavigation().moveTo(this.path, 1.0D);
				// The completion tick still consumes the liquid-jump draw (on:232-234).
				if (this.mob.getRandom().nextFloat() < 0.8F && (inWater || inLava)) {
					this.mob.getJumpControl().jump();
				}
				return;
			}
		}
		if (followPath && !this.path.isDone()) { // on:157
			this.mob.getNavigation().moveTo(this.path, 1.0D);
			// on:216-218/228-230 的台阶/撞墙跳由宿主 MoveControl 承载（与蛛形纲载体一致）。
			if (this.mob.getRandom().nextFloat() < 0.8F && (inWater || inLava)) { // on:232-234
				this.mob.getJumpControl().jump();
			}
		} else {
			if (this.path != null) { // on:238-249
				// on:239-242：此处直接调 findNonPlayerToAttack（og:1547-1553 默认 null，无随机数）。
				j = this.findPlayerToAttack(range);
				this.setTarget(j);
				if (j != null) {
					this.path = this.mob.getNavigation().createPath(j, 1);
					return;
				}
			}
			this.path = null; // on:251-252
		}
	}

	/** canonical {@code tn.findPlayerToAttack:68-80} + {@code abw.getClosestVulnerablePlayer:4945-4982}。 */
	private LivingEntity findPlayerToAttack(float maxDistance) {
		if (!(this.mob.level() instanceof ServerLevel server)) return null;
		float range = maxDistance;
		if (((MiteEntityIdentity.PigmanAngerState) this.mob).mite$anger() < 1) range /= 4.0F; // tn:69-71
		double cy = this.mob.getY() + this.mob.getBbHeight() / 2.0F; // abw:4947
		Player closest = null;
		double best = -1.0;
		for (Player player : server.players()) {
			if (!player.isAlive() || player.isSpectator() || player.getAbilities().invulnerable) continue;
			double limit = range;
			if (player.isShiftKeyDown()) limit *= 0.8F; // abw:4961-4963
			if (player.isInvisible()) limit *= 0.7F * Math.max(0.1F, player.getArmorCoverPercentage()); // abw:4965-4972
			double distance = player.distanceToSqr(this.mob.getX(), cy, this.mob.getZ());
			if (distance < limit * limit && (best == -1.0 || distance < best)
					&& this.mob.getSensing().hasLineOfSight(player)) { // abw:4974 严格 < 且需视线
				best = distance;
				closest = player;
			}
		}
		if (closest != null && closest != this.mob.getTarget()) {
			((MiteEntityIdentity.PigmanAngerState) this.mob).mite$angerAt(closest); // tn:75-77 c(target)
		}
		return closest;
	}

	/** canonical {@code tm.a:173-182}：aC<=0 && dist<1.75 && 垂直重叠 ⇒ 持物才挥臂，aC=20，attackEntityAsMob。 */
	private void attack(LivingEntity target, float dist) {
		AABB self = this.mob.getBoundingBox();
		AABB other = target.getBoundingBox();
		if (this.attackCooldown <= 0 && dist < 1.75F && other.maxY > self.minY && other.minY < self.maxY) {
			if (!this.mob.getMainHandItem().isEmpty()) {
				this.mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND,
						net.minecraft.world.item.component.SwingAnimation.DEFAULT);
			}
			this.attackCooldown = 20;
			if (this.mob.level() instanceof ServerLevel server) {
				this.mob.doHurtTarget(server, target);
			}
		}
	}

	/** canonical {@code on.bK:256-299}：10 次 13×7×13 采样，取最重权重点建路（非 intensive）。 */
	private void bK() {
		float heaviest = -100.0F;
		int ex = Mth.floor(this.mob.getX()), ey = Mth.floor(this.mob.getY()), ez = Mth.floor(this.mob.getZ());
		int sx = ex, sy = ey, sz = ez;
		boolean any = false;
		for (int i = 0; i < 10; i++) {
			int x = ex + this.mob.getRandom().nextInt(13) - 6;
			int y = ey + this.mob.getRandom().nextInt(7) - 3;
			int z = ez + this.mob.getRandom().nextInt(13) - 6;
			float w = this.mob.getWalkTargetValue(new net.minecraft.core.BlockPos(x, y, z), this.mob.level());
			if (!any || w > heaviest) {
				any = true;
				heaviest = w;
				sx = x; sy = y; sz = z;
			}
		}
		if (heaviest > -100.0F) {
			Path p = this.mob.getNavigation().createPath(sx, sy, sz, 1);
			if (p != null) {
				this.path = p;
				this.mob.getNavigation().moveTo(p, 1.0D);
			}
		}
	}

	/** canonical {@code tn.findTargetEntityItem:83-91}：{@code E.b(max, max*0.25, max)} 内首个金物。 */
	private ItemEntity findTargetEntityItem(float maxDistance) {
		AABB box = this.mob.getBoundingBox().inflate(maxDistance, maxDistance * 0.25F, maxDistance);
		for (ItemEntity item : this.mob.level().getEntitiesOfClass(ItemEntity.class, box)) {
			if (willPickupAsValuable(item.getItem())) {
				return item;
			}
		}
		return null;
	}

	/**
	 * canonical {@code tn.willPickupAsValuable:204-206}：{@code getItemSubtype()==0 && k()==0 && hasMaterial(akc.gold)}。
	 * The port splits appleGold subtype 1 into ENCHANTED_GOLDEN_APPLE; the material table alone includes both.
	 */
	public static boolean willPickupAsValuable(ItemStack stack) {
		return !stack.isEmpty() && !stack.is(Items.ENCHANTED_GOLDEN_APPLE)
				&& stack.getDamageValue() == 0 && MitePlayerMaterialLookup.hasR196Material(stack, "gold");
	}

	private void setTarget(LivingEntity target) {
		if (this.mob.getTarget() == target) return;
		MiteAIRetarget.beginAiAssignment(this.mob);
		try {
			this.mob.setTarget(target);
		} finally {
			MiteAIRetarget.endAiAssignment(this.mob);
		}
	}
}
