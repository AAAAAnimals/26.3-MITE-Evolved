package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * R196 银甲覆盖与「吸取（drain）」抗性。
 *
 * <ul>
 *   <li>{@code of.getSilverArmorCoverage:1186-1205}：遍历 {@code getWornItems()}，
 *       对**银质护甲**累加 {@code armor.getCoverage() * armor.getDamageFactor(item_stack, owner)}；</li>
 *   <li>{@code wh.getCoverage:347-353} = {@code getNumComponentsForDurability() / 24.0F}（锁链甲再 ÷2）——
 *       端口部件数见 {@link MiteArmor#components(String)}；</li>
 *   <li>{@code wh.getDamageFactor:216-231}：非玩家持有者返回 0.5；玩家且耐久仅剩最后 1 点返回 0；
 *       否则 {@code min(2 - damage / maxDamage * 2, 1)}；</li>
 *   <li>{@code of.getResistanceToDrain:1218-1220} = 银甲覆盖 × 0.5；
 *       {@code of.getDrainAfterResistance:1226-1228} = {@code round(drain * (1 - 抗性))}。</li>
 * </ul>
 *
 * <p>材质适配以注册时一一对应的 {@code mite:silver_*} 标识；普通甲/锁链甲与马铠
 * 各走 canonical 独立分支，保留零耐久浮点语义。马的 worn-items 仅含鞍与马铠。
 */
public final class MiteSilverArmorCoverage {
	/** uf:2270 / og:1430: armor array order is feet, legs, chest, head; preserve float summation order. */
	private static final EquipmentSlot[] WORN_SLOTS = {
			EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
	};

	private MiteSilverArmorCoverage() {
	}

	/** R196 {@code of.getSilverArmorCoverage:1186-1205}。 */
	public static float coverage(LivingEntity entity) {
		if (entity instanceof net.minecraft.world.entity.animal.equine.AbstractHorse) {
			// rs:327-328: saddle (never silver) then barding, not humanoid armor slots.
			return pieceCoverage(entity.getItemBySlot(EquipmentSlot.BODY), entity);
		}
		float total = 0.0F;

		for (EquipmentSlot slot : WORN_SLOTS) {
			total += pieceCoverage(entity.getItemBySlot(slot), entity);
		}

		return total;
	}

	/** R196 {@code of.getResistanceToDrain:1218-1220} = 银甲覆盖 × 0.5F。 */
	public static float drainResistance(LivingEntity entity) {
		return coverage(entity) * 0.5F;
	}

	/** R196 {@code of.getDrainAfterResistance:1226-1228}。 */
	public static int drainAfterResistance(LivingEntity entity, int drain) {
		return Math.round(drain * (1.0F - drainResistance(entity)));
	}

	/** R196 {@code of.getResistanceToShadow:1222-1224} = 银甲覆盖 × 0.5F（与吸取抗性同式）。 */
	public static float shadowResistance(LivingEntity entity) {
		return coverage(entity) * 0.5F;
	}

	/** R196 {@code of.getAmountAfterResistance(amount, 4):1230-1251} = {@code amount × (1 - 抗性)}。 */
	public static float shadowAfterResistance(LivingEntity entity, float amount) {
		return amount * (1.0F - shadowResistance(entity));
	}

	private static float pieceCoverage(ItemStack stack, LivingEntity owner) {
		if (stack.isEmpty()) {
			return 0.0F;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (!"mite".equals(id.getNamespace()) || !id.getPath().startsWith("silver_")) {
			return 0.0F;
		}

		String type = id.getPath().substring("silver_".length());
		if (type.equals("horse_armor")) {
			return 1.0F; // ItemHorseArmor.getCoverage:46-47; no durability factor.
		}
		boolean chain = type.endsWith("_chain");
		if (chain) {
			type = type.substring(0, type.length() - "_chain".length());
		}
		if (!type.equals("helmet") && !type.equals("chestplate") && !type.equals("leggings") && !type.equals("boots")) {
			return 0.0F;
		}
		float coverage = MiteArmor.components(type) / 24.0F;
		return (chain ? coverage / 2.0F : coverage) * damageFactor(stack, owner);
	}

	/** R196 {@code wh.getDamageFactor:216-231}。 */
	private static float damageFactor(ItemStack stack, LivingEntity owner) {
		if (owner != null && !(owner instanceof net.minecraft.world.entity.player.Player)) {
			return 0.5F;
		}
		int maxDamage = stack.getMaxDamage();

		if (maxDamage > 1 && stack.getDamageValue() >= maxDamage - 1) {
			return 0.0F;
		}

		float factor = 2.0F - (float) stack.getDamageValue() / maxDamage * 2.0F;
		return Math.min(factor, 1.0F);
	}
}
