package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.cubemob.Slime;

/**
 * R196 移动速度加成/减速（{@code of.getSpeedBoostVsSlowDown:2013-2032}）与**镇抗性**
 * （{@code of.getResistanceToParalysis:1214-1216}）。
 *
 * <pre>
 * getSpeedBoostVsSlowDown():
 *    nj slow  = this.b(ni.d);                              // 减速药水
 *    nj boost = this.b(ni.c);                              // 速度药水
 *    float slow_amount  = slow  == null ? 0.0F : (slow.c()  + 1) * -0.2F;   // .c() = amplifier
 *    float boost_amount = boost == null ? 0.0F : (boost.c() + 1) *  0.2F;
 *    if (this.K) slow_amount -= 0.75F;                     // K：在蛛网内（arp.a(...)→nn.am() 置位）
 *    double overall = slow_amount + boost_amount;
 *    if (overall &lt; 0.0) overall *= 1.0F - this.getResistanceToParalysis();
 *    return (float) overall;
 *
 * getResistanceToParalysis():  aaw.getFreeActionModifier(this) * (0.8F / aau.free_action.getNumLevels())   // = level * 0.2
 * getSpeedBoostOrSlowDownFactor():  ls.a(1.0F + getSpeedBoostVsSlowDown(), 0.0F, 4.0F)   // clamp [0,4]
 * </pre>
 *
 * <p>真实消费点（本类供其使用）：{@code uf:686}（玩家移动 {@code aR *= factor}）、{@code og:836}
 * （{@code isPreventedFromSwimmingDueToParalyzation = factor &lt; -0.5F}）、{@code of:973}（{@code getClimbingSpeed}）、
 * {@code uc:54}、{@code bfe:749}（渲染）。
 *
 * <p>玩家速度、攀爬与 FloatGoal 消费同一公式；蛛网输入来自
 * {@code W07R196WebContactMixin} 的 transient nn.K，不再查脚格。
 * K 在正常移动开始消耗，在最终 AABB 网接触后重置；独立宿主蛛网阻滞被该根取消。
 *
 * <p>源余差：现代其它方块回调仍按整段轨迹延后执行，尚未恢复 nn.D 中网与其它材质的
 * XYZ 交错顺序。旧 AI og:828-837 入水消费者仍需逐种恢复，不能由 FloatGoal 一概代替。
 */

public final class MiteStatusResistance {
	private MiteStatusResistance() {
	}

	private static final EquipmentSlot[] WORN_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	/** R196 {@code of.getResistanceToParalysis:1214-1216}（{@code free_action} 4 级 → 每级 0.2）。 */
	public static float paralysisResistance(LivingEntity entity) {
		return freeActionModifier(entity) * (0.8F / 4.0F);
	}

	/**
	 * R196 aaw:132-150,393-395 takes the maximum over ae(): player armor (uf:2082-2084),
	 * or mob main hand plus armor (og:937-962). The modern offhand has no R196 slot.
	 */
	public static int freeActionModifier(LivingEntity entity) {
		int max = entity instanceof Mob
				? Math.max(0, MiteEnchantments.itemLevel(entity.getMainHandItem(), "mite:free_action")) : 0;

		for (EquipmentSlot slot : WORN_SLOTS) {
			int level = MiteEnchantments.itemLevel(entity.getItemBySlot(slot), "mite:free_action");

			if (level > max) {
				max = level;
			}
		}

		return max;
	}

	/** R196 {@code of.getSpeedBoostVsSlowDown:2013-2028}。 */
	public static float speedBoostVsSlowDown(LivingEntity entity) {
		MobEffectInstance slow = entity.getEffect(MobEffects.SLOWNESS);   // R196 ni.d（potion.moveSlowdown）
		MobEffectInstance boost = entity.getEffect(MobEffects.SPEED);     // R196 ni.c（potion.moveSpeed）
		float slowAmount = slow == null ? 0.0F : (slow.getAmplifier() + 1) * -0.2F;
		float boostAmount = boost == null ? 0.0F : (boost.getAmplifier() + 1) * 0.2F;

		if (isInWeb(entity)) {
			slowAmount -= 0.75F; // R196 this.K
		}

		double overall = slowAmount + boostAmount;

		if (overall < 0.0) {
			overall *= 1.0F - paralysisResistance(entity);
		}

		return (float) overall;
	}

	/** R196 {@code of.getSpeedBoostOrSlowDownFactor:2030-2032} = {@code ls.a(1+factor, 0, 4)}。 */
	public static float speedBoostOrSlowDownFactor(LivingEntity entity) {
		return Mth.clamp(1.0F + speedBoostVsSlowDown(entity), 0.0F, 4.0F);
	}

	/** R196 {@code aaw.getSpeedModifier:385-387} = {@code 1.0F + a(aau.speed, entity.ae()) * 0.05F}（`speed` 附魔，护甲取最大）。 */
	public static float speedModifier(LivingEntity entity) {
		int level = 0;

		for (EquipmentSlot slot : WORN_SLOTS) {
			int value = MiteEnchantments.itemLevel(entity.getItemBySlot(slot), "mite:speed");

			if (value > level) {
				level = value;
			}
		}

		return 1.0F + level * 0.05F;
	}

	/** R196 {@code og.isPreventedFromSwimmingDueToParalyzation:835-837} = {@code getSpeedBoostVsSlowDown() < -0.5F}。 */
	public static boolean preventedFromSwimmingDueToParalyzation(LivingEntity entity) {
		return speedBoostVsSlowDown(entity) < -0.5F;
	}

	/**
	 * R196 {@code of.getClimbingSpeed:972-975}（攀爬速度，消费点 {@code of:1773-1775} {@code this.y = getClimbingSpeed()}）。
	 *
	 * <pre>
	 * of:972  float factor = this.getSpeedBoostOrSlowDownFactor();   // clamp(1+speedBoost, 0, 4)
	 * of:974  return factor &lt; 1.0F ? 0.2F * (factor * 0.7F + 0.3F) : 0.2F * factor;
	 * </pre>
	 *
	 * <p>{@code EntityGelatinousCube.getClimbingSpeed:451-453} 覆写为常数 {@code 0.2F}（软泥/果冻/布丁族，不随减速变化）。
	 */
	public static float climbingSpeed(LivingEntity entity) {
		if (entity instanceof Slime) {
			return 0.2F; // EntityGelatinousCube.getClimbingSpeed:451-453 覆写
		}

		float factor = speedBoostOrSlowDownFactor(entity);
		return factor < 1.0F ? 0.2F * (factor * 0.7F + 0.3F) : 0.2F * factor;
	}

	/**
	 * R196 {@code pp.isEntityBuoyant:14-25}（浮力门）：{@code if (this.a.G) return true; else if ( paralyzed ) return false; ...}。
	 *
	 * <p>即：**水平碰撞**（{@code of.G}，R196 在 {@code nn.moveEntity:1149} 置位）时不减浮力；否则麻痹（{@code speedBoostVsSlowDown < -0.5F}）
	 * 即视为不浮（沉底、不能起浮）。消费点：浮力/AI 起跳（{@code pp.a()/e()/b()} ↔ 现代 {@code FloatGoal}）。
	 *
	 * <p>土元素在前两门之后要求目标血量大于零，且 floor(footY + 1.0E-4F)+1 的方块材质为岩浆（pp:10-24）。
	 */
	public static boolean isBuoyant(LivingEntity entity) {
		if (entity.horizontalCollision) {
			return true; // R196 pp:15 this.a.G
		}
		if (preventedFromSwimmingDueToParalyzation(entity)) {
			return false; // R196 pp:17
		}
		// pp:19-21: Earth elemental floats only for a live target while deep in lava.
		if (entity instanceof MiteEarthElemental earth) {
			LivingEntity target = earth.getTarget();
			if (target == null || target.getHealth() <= 0.0F) return false;
			net.minecraft.core.BlockPos foot = net.minecraft.core.BlockPos.containing(
					entity.getX(), entity.getY() + (double) 1.0E-4F, entity.getZ());
			net.minecraft.core.BlockPos aboveFoot = foot.above();
			return entity.level().getFluidState(aboveFoot).is(net.minecraft.tags.FluidTags.LAVA);
		}
		return true;
	}

	/** R196 nn.K: destination collision sets it; the next normal move consumes it. */
	private static boolean isInWeb(LivingEntity entity) {
		if (((MiteWebContactState) entity).mite$isInWeb()) return true;

		// R196 K may be cleared by an earlier move in the same tick. Keep a live
		// occupancy fallback so the Free Action speed factor still sees the web.
		net.minecraft.world.phys.AABB box = entity.getBoundingBox();
		int minX = Mth.floor(box.minX + 0.001), minY = Mth.floor(box.minY + 0.001), minZ = Mth.floor(box.minZ + 0.001);
		int maxX = Mth.floor(box.maxX - 0.001), maxY = Mth.floor(box.maxY - 0.001), maxZ = Mth.floor(box.maxZ - 0.001);
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				for (int z = minZ; z <= maxZ; z++) {
					if (entity.level().getBlockState(new BlockPos(x, y, z)).is(net.minecraft.world.level.block.Blocks.COBWEB)) {
						return true;
					}
				}
			}
		}
		return false;
	}
}
