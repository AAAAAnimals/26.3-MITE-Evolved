package com.mite.content;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * canonical {@code og.java:621-671}（{@code tryPickUpItems} 内的食物/修理拾取分支）+
 * {@code og.java:1304-1306,1322-1328}（{@code isRepairItem}/{@code willUseForRepair}/{@code onRepairItemPickup}）。
 *
 * <p>canonical 语义（逐行）：
 * <ul>
 *   <li>{@code :621} 门：{@code !world.isRemote && !dead && maxHealth > 0}；</li>
 *   <li>{@code :624-626} 若可驯服且已驯服且血量 &gt; 50% ⇒ 不吃；</li>
 *   <li>{@code :628-631} {@code food_or_repair_item_pickup_cooldown > 0} ⇒ 递减并<b>整轮跳过拾取</b>；</li>
 *   <li>{@code :642-644} {@code willUseForRepair(stack)} ⇒ {@code onRepairItemPickup(stack)}（{@code :1326-1328}
 *       治疗 50% 最大生命）；</li>
 *   <li>{@code :651-666} 成功则冷却 400、栈 -1、播 {@code random.pop}（音量 0.2、音高
 *       {@code ((nextFloat()-nextFloat())*0.7+1)*2}）、栈空销毁否则 {@code age = -18000}、
 *       {@code refreshDespawnCounter(-2400)}、{@code break}。</li>
 * </ul>
 *
 * <p>覆写表（canonical 逐类）：{@code sb.java:109-111} 雪人 = {@code yc.aF}(snowball)；
 * {@code tr.java:336-338} 骷髅 = {@code yc.aZ}(bone)；基类 {@code og.java:1304-1306} 返回 false。
 */
public interface MiteRepairPickup {

	/** canonical {@code food_or_repair_item_pickup_cooldown}。 */
	int mite$getRepairPickupCooldown();

	void mite$setRepairPickupCooldown(int value);

	/** canonical {@code og.isRepairItem(ye)} 的分派（端口按实体类型）。 */
	static boolean isRepairItem(Mob mob, ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		if (mob instanceof SnowGolem) {
			return stack.is(Items.SNOWBALL);
		}
		if (mob instanceof AbstractSkeleton) {
			return stack.is(Items.BONE);
		}
		return false;
	}

	/** canonical {@code og.willUseForRepair(ye)}：{@code healthFraction < 1 && isRepairItem}。 */
	static boolean willUseForRepair(Mob mob, ItemStack stack) {
		return mob.getHealth() < mob.getMaxHealth() && isRepairItem(mob, stack);
	}

	/** canonical {@code og.canEat()}：{@code !isDeadOrDying() && !dead && maxHealth > 0}。 */
	static boolean canEat(Mob mob) {
		return !mob.isDeadOrDying() && mob.getMaxHealth() > 0.0F;
	}

	/** 端口是否有可用的实体类型门（保留给后续扩展）。 */
	static boolean hasEntityType(Mob mob, EntityType<?> type) {
		return mob.getType() == type;
	}
}
