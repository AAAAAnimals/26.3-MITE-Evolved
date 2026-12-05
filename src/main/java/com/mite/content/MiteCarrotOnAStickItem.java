package com.mite.content;

import java.util.function.Supplier;

import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * R196 {@code ws}（胡萝卜钓竿）—— canonical {@code ws.java}：
 * <ul>
 *   <li>{@code ws.java:7} 9 款共用同一图标 {@code "carrot_on_a_stick"}；</li>
 *   <li>{@code ws.java:10} 堆叠 1、耐久 25；</li>
 *   <li>{@code ws.java:57-72} 骑猪时耗 7 耐久并加速猪；</li>
 *   <li>{@code ws.java:80-83} 耐久耗尽时产出**同材质**钓竿（{@code getFishingRodItem()}）。</li>
 * </ul>
 * 26.3 的 {@code FoodOnAStickItem} 行为等价，但破坏时固定转为 vanilla {@code fishing_rod}；
 * 本类覆写 {@code use} 以改指同材质的 {@code mite:*_fishing_rod}（忠实 {@code ws.java:80-83}）。
 */
public class MiteCarrotOnAStickItem extends Item {
	private final Supplier<Item> producedRod;

	public MiteCarrotOnAStickItem(Supplier<Item> producedRod, Item.Properties properties) {
		super(properties);
		this.producedRod = producedRod;
	}

	/** ws.getItemProducedWhenDestroyed:81-83, shared by nibbling and boost wear. */
	public ItemStack damageAndConvert(ItemStack stack, int damage, Player player, EquipmentSlot slot) {
		var patch = stack.getComponentsPatch();
		ItemStack result = stack.hurtAndConvertOnBreak(damage, this.producedRod.get(), player, slot);
		if (!result.isEmpty() && result.getItem() != this) {
			result.applyComponents(patch);
			result.setDamageValue(0);
		}
		return result;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack itemStack = player.getItemInHand(hand);
		// canonical ws.java:57-72：全程只在服务端逻辑里改状态，客户端恒返回 false（现代 PASS）
		if (level.isClientSide()) {
			return InteractionResult.PASS;
		}
		Entity vehicle = player.getControlledVehicle();
		// canonical ws.java:58 player.ag() && player.o instanceof ry
		if (player.isPassenger() && vehicle instanceof Mob pig && vehicle.is(EntityTypes.PIG)) {
			// canonical ws.java:61 if (item_stack.l() - item_stack.k() >= 7)
			if (itemStack.getMaxDamage() - itemStack.getDamageValue() < 7) {
				return InteractionResult.PASS;
			}
			// canonical ws.java:62-65：服务端 + pig.bU().h()（可加速门）→ pig.bU().g()（启动加速）+ 扣 7 耐久。
			// bU() 即猪身上的 pl（本 goal）；端口用 MitePigRideGoal.forMob 桥接同一实例。
			MitePigRideGoal ride = MitePigRideGoal.forMob(pig);
			if (ride != null && ride.canBoost()) {
				ride.startBoost();                                            // pl:146-150 g()
				EquipmentSlot slot = hand.asEquipmentSlot();
				ItemStack result = damageAndConvert(itemStack, 7, player, slot);
				return InteractionResult.SUCCESS_SERVER.heldItemTransformedTo(result);
			}
			// 门未过：canonical 仍 return true（:67），但不扣耐久、不加速
			return InteractionResult.SUCCESS_SERVER;
		}
		player.awardStat(Stats.ITEM_USED.get(this));
		return InteractionResult.PASS;
	}
}
