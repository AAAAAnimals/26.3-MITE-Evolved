package com.mite.food;

import com.mite.player.MitePlayerData;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** R196活动消耗的共同生产入口；数值来自 aaw:401-402。 */
public final class MiteActivityHunger {
	private MiteActivityHunger() {}

	public static float enduranceModifier(Player player) {
		int level = 0;
		var holder = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.get(Identifier.fromNamespaceAndPath("mite", "endurance"));
		if (holder.isPresent()) {
			for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
					EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				level = Math.max(level, EnchantmentHelper.getItemEnchantmentLevel(holder.get(), player.getItemBySlot(slot)));
			}
		}
		return 1.0F - level * 0.2F;
	}

	/**
	 * canonical 里**乘耐力**的入口：{@code bdc.java:159-161} / {@code bdc.java:200-202}
	 * 都是 {@code addHungerClientSide(0.01F * aaw.getEnduranceModifier(...))}（{@code aaw.java:401-402}）。
	 */
	public static void add(Player player, float amount) {
		if (player.level().isClientSide() || player.isSpectator() || player.getAbilities().invulnerable
				|| player.getAbilities().instabuild || !(player.getFoodData() instanceof MiteFoodData food)
				|| !(player instanceof MitePlayerData)) return;
		food.mite$stats().addHunger(amount * enduranceModifier(player));
	}

	/**
	 * canonical 里**不乘耐力**的入口（原式直接 {@code addHungerClientSide/addHungerServerSide(数量)}）：
	 * 起跳 {@code ka.java:217-219}、液体起跳 {@code of.java:2104-2106}、骑船 {@code uf.java:1693-1695}。
	 *
	 * <p>门槛与 {@link #add} 完全一致——{@code uf.java:1836-1845} 两个 addHunger* 都只门
	 * {@code !bG.d}（无敌）与 {@code !bG.a}（instabuild），此处另加的旁观/客户端判断是端口既有的服务端权威约定。
	 */
	public static void addRaw(Player player, float amount) {
		if (player.level().isClientSide() || player.isSpectator() || player.getAbilities().invulnerable
				|| player.getAbilities().instabuild || !(player.getFoodData() instanceof MiteFoodData food)
				|| !(player instanceof MitePlayerData)) return;
		food.mite$stats().addHunger(amount);
	}
}
