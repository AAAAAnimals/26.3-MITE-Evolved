package com.mite.content;

import com.mite.mixin.ItemEntityAgeAccessor;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * O-289：canonical {@code og:651-663} 的**拾取尾巴**（食物 / 修理物 / 通用拾取共用同一段代码）。
 *
 * <pre>
 * this.food_or_repair_item_pickup_cooldown = 400;   // 贵重物品分支 40（由调用方决定）
 * item_stack.b--;                                   // 栈 −1
 * this.a("random.pop", 0.2F, ((ab.nextFloat() - ab.nextFloat()) * 0.7F + 1.0F) * 2.0F);
 * if (item_stack.b == 0) entity_item.x();           // 空栈 ⇒ 移除实体
 * else entity_item.a = -18000;                      // Age（**不是**拾取延迟）
 * this.refreshDespawnCounter(-2400);                // 端口无等价物 ⇒ 登记缺口
 * </pre>
 *
 * <p><b>RNG</b>：每次成功拾取 **2 次实体 {@code nextFloat}**（先减后减，顺序不可换，pitch 用）；
 * 空栈/非空栈两条路径都一样抽。
 *
 * <p>{@code Age = -18000} 走 {@link ItemEntityAgeAccessor}（{@code @Accessor("age")}），
 * **不是** 现代的无限寿命 setter（那是 −32768），**也不是**拾取延迟。
 */
public final class MiteItemPickup {
	private MiteItemPickup() {
	}

	/** canonical {@code og:651-663}（不含 cooldown 与 despawn 计数，二者由调用方负责/登记）。 */
	public static void tail(Mob self, ItemEntity item) {
		item.getItem().shrink(1);

		// canonical `this.a("random.pop", 0.2F, ((nextFloat() - nextFloat()) * 0.7F + 1.0F) * 2.0F)`
		float pitch = (self.getRandom().nextFloat() - self.getRandom().nextFloat()) * 0.7F + 1.0F;
		self.level().playSound(null, self.getX(), self.getY(), self.getZ(),
				SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.2F, pitch * 2.0F);

		if (item.getItem().isEmpty()) {
			item.discard(); // canonical `if (item_stack.b == 0) entity_item.x();`
		} else {
			((ItemEntityAgeAccessor) item).mite$setAge(-18000); // canonical `entity_item.a = -18000;`
		}
	}
}
