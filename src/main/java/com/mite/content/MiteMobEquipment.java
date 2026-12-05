package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/**
 * R196 生物装备随机化（{@code ye.randomizeForMob:992-998}）。
 *
 * <pre>
 * randomizeForMob(owner, may_be_enchanted):
 *   if (may_be_enchanted) owner.enchantEquipment(this);          // og:1109-1114
 *   applyRandomItemStackDamageForMob(owner);                     // ye:948-976
 * </pre>
 *
 * <p>{@code applyRandomItemStackDamageForMob}：
 * <ul>
 *   <li>{@code g()}（可损伤）且有品质、品质 ≥ average、未附魔（{@code y()}）时，取工具/护甲/唯一材质；
 *       若材质为 wood 或 leather → 品质降一级（{@code getNextLower()}）。</li>
 *   <li>{@code fraction_damaged = (y() ? 0.5F : 0.7F) + 0.3F * rand.nextFloat()}；
 *       {@code damage = (int)(l() * fraction_damaged)}，若 ≥ {@code l()} 则取 {@code l() - 1}；
 *       {@code setItemDamage(damage)}。</li>
 * </ul>
 *
 * <p>{@code mayBeEnchanted} 分支已接：{@code MiteMobEnchant.equip}（R196 {@code og.enchantEquipment:1109-1114}
 * + {@code aaw.a:198-221}，tension 取 {@code MiteMobArmor.tension} = {@code abw.I:5506-5520}），
 * 附魔在随机损伤**之前**应用（{@code fraction_damaged} 依赖已附魔）。
 *
 * <p><b>登记（近似）</b>：材质识别以端口物品 id 前缀近似（{@code wooden_*}/{@code leather_*}），
 * canonical 为 {@code xj.getToolMaterial()}/{@code wh.getArmorMaterial()}/{@code Item.getExclusiveMaterial()}。
 */
public final class MiteMobEquipment {
	private MiteMobEquipment() {
	}

	/** R196 {@code ye.randomizeForMob(og owner, boolean may_be_enchanted)}。返回可能被替换的栈（书本 → 附魔书）。 */
	public static ItemStack randomizeForMob(Mob owner, ItemStack stack, boolean mayBeEnchanted) {
		ItemStack result = mayBeEnchanted ? MiteMobEnchant.equip(owner, stack) : stack;
		applyRandomDamageForMob(owner, result);
		return result;
	}

	/** R196 {@code ye.applyRandomItemStackDamageForMob:948-976}。 */
	public static void applyRandomDamageForMob(Mob owner, ItemStack stack) {
		if (stack.isEmpty() || !stack.isDamageableItem()) {
			return;
		}

		MiteQuality quality = MiteQuality.of(stack);
		if (quality == null && MiteItemQuality.hasQuality(stack)) {
			quality = MiteItemQuality.defaultQuality(stack); // ye.getQuality -> yc.getDefaultQuality
			MiteQuality.set(stack, quality);
		}

		if (quality != null && quality.isAverageOrHigher() && !stack.isEnchanted()) {
			String material = materialOf(stack);

			if ("wood".equals(material) || "leather".equals(material)) {
				MiteQuality.set(stack, quality.getNextLower());
			}
		}

		float fractionDamaged = (stack.isEnchanted() ? 0.5F : 0.7F) + 0.3F * owner.getRandom().nextFloat();
		int maxDamage = stack.getMaxDamage();
		int damage = (int) (maxDamage * fractionDamaged);

		if (damage >= maxDamage) {
			damage = maxDamage - 1;
		}

		stack.setDamageValue(Math.max(damage, 0));
	}

	/**
	 * O-157 (09-05): the R196 material category comes from the canonical equipment data, not from an item-id
	 * prefix. Source: {@code port_to_r196_ids.tsv} rows whose {@code material} column is {@code akc.d} (wood)
	 * or {@code akc.leather} -- the same table that drives {@code ye:952-961}
	 * ({@code xj.getToolMaterial} / {@code wh.getArmorMaterial} / {@code getExclusiveMaterial}).
	 * Every id below is a direct row of that TSV (both the {@code minecraft:} and {@code mite:} spellings of
	 * port-owned items); a guard re-derives the list from the TSV so it cannot drift.
	 */
	private static final java.util.Set<String> WOOD_ITEMS = java.util.Set.of(
			"minecraft:bow", "mite:bow",
			"minecraft:club_wood", "mite:club_wood", "minecraft:wood_club", "mite:wood_club",
			"minecraft:cudgel_wood", "mite:cudgel_wood", "minecraft:wood_cudgel", "mite:wood_cudgel",
			"minecraft:shovel_wood", "mite:shovel_wood", "minecraft:wood_shovel", "mite:wood_shovel",
			"minecraft:stick", "mite:stick");

	private static final java.util.Set<String> LEATHER_ITEMS = java.util.Set.of(
			"minecraft:leather", "mite:leather", "minecraft:sinew", "mite:sinew",
			"minecraft:boots_cloth", "mite:boots_cloth", "minecraft:leggings_cloth", "mite:leggings_cloth",
			"minecraft:chestplate_cloth", "mite:chestplate_cloth", "minecraft:helmet_cloth", "mite:helmet_cloth",
			"minecraft:leather_boots", "mite:leather_boots", "minecraft:leather_leggings", "mite:leather_leggings",
			"minecraft:leather_chestplate", "mite:leather_chestplate", "minecraft:leather_helmet", "mite:leather_helmet");

	/** R196 {@code xj.getToolMaterial()}/{@code wh.getArmorMaterial()}/{@code getExclusiveMaterial()} -> wood/leather. */
	static String materialOf(ItemStack stack) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return null;
		}

		String key = id.toString();

		if (WOOD_ITEMS.contains(key)) {
			return "wood";
		}

		if (LEATHER_ITEMS.contains(key)) {
			return "leather";
		}

		return null;
	}
}
