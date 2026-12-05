package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import java.util.Map;

/**
 * S1-066：地下世界宝箱条目的 canonical key → 现代 {@link Item} 映射。
 *
 * <p>未注册的 key 返回 {@code null}（调用方记录未完成并跳过内容，**不回退现代默认物品**）。
 */
public final class MiteUnderworldItems {
	private MiteUnderworldItems() {
	}

	private static final Map<String, Identifier> IDS = Map.ofEntries(
			Map.entry("ancient_metal_nugget", Identifier.fromNamespaceAndPath("mite", "ancient_metal_nugget")),
			Map.entry("ancient_metal_ingot", Identifier.fromNamespaceAndPath("mite", "ancient_metal_ingot")),
			Map.entry("gunpowder", Identifier.withDefaultNamespace("gunpowder")),
			Map.entry("string", Identifier.withDefaultNamespace("string")),
			Map.entry("bowl", Identifier.withDefaultNamespace("bowl")),
			Map.entry("bucket_ancient_metal", Identifier.fromNamespaceAndPath("mite", "bucket_ancient_metal")),
			Map.entry("ancient_metal_coin", Identifier.fromNamespaceAndPath("mite", "ancient_metal_coin")),
			Map.entry("record_underworld", Identifier.fromNamespaceAndPath("mite", "record_underworld")),
			Map.entry("record_descent", Identifier.fromNamespaceAndPath("mite", "record_descent")),
			Map.entry("record_wanderer", Identifier.fromNamespaceAndPath("mite", "record_wanderer")),
			Map.entry("record_legends", Identifier.fromNamespaceAndPath("mite", "record_legends")),
			Map.entry("name_tag", Identifier.withDefaultNamespace("name_tag")),
			Map.entry("horse_armor_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_horse_armor")),
			Map.entry("fishing_rod_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_fishing_rod")),
			Map.entry("pickaxe_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_pickaxe")),
			Map.entry("shovel_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_shovel")),
			Map.entry("dagger_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_dagger")),
			Map.entry("sword_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_sword")),
			Map.entry("bow_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_bow")),
			Map.entry("boots_chain_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_boots_chain")),
			Map.entry("legs_chain_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_leggings_chain")),
			Map.entry("plate_chain_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_chestplate_chain")),
			Map.entry("helmet_chain_ancient_metal", Identifier.fromNamespaceAndPath("mite", "ancient_metal_helmet_chain")),
			Map.entry("enchanted_book", Identifier.withDefaultNamespace("enchanted_book")));

	/**
	 * 解析 key 对应的现代物品；未映射或未注册返回 null。
	 * **必须用 {@code getOptional}**：`DefaultedMappedRegistry.getValue` 对缺失键回退默认（ITEM 默认=air），
	 * 会产生 AIR 假写入（Astra r18 P1-C）。
	 */
	public static Item resolve(String key) {
		Identifier id = IDS.get(key);
		if (id == null) {
			return null;
		}
		return BuiltInRegistries.ITEM.getOptional(id).orElse(null);
	}

	/** Canonical aau:6-43, all 38 registered enchantment identities (no extra random calls). */
	private static final Map<Integer, String> ENCHANT_NAMES = Map.ofEntries(
			Map.entry(0, "mite:protection"), Map.entry(1, "mite:fire_protection"),
			Map.entry(2, "mite:fall_protection"), Map.entry(3, "mite:explosion_protection"),
			Map.entry(4, "mite:projectile_protection"), Map.entry(5, "minecraft:respiration"),
			Map.entry(6, "minecraft:aqua_affinity"), Map.entry(7, "minecraft:thorns"),
			Map.entry(16, "minecraft:sharpness"), Map.entry(17, "minecraft:smite"),
			Map.entry(18, "minecraft:bane_of_arthropods"), Map.entry(19, "minecraft:knockback"),
			Map.entry(20, "minecraft:fire_aspect"), Map.entry(21, "minecraft:looting"),
			Map.entry(32, "mite:digging"), Map.entry(33, "minecraft:silk_touch"),
			Map.entry(34, "minecraft:unbreaking"), Map.entry(35, "minecraft:fortune"),
			Map.entry(48, "minecraft:power"), Map.entry(49, "minecraft:punch"),
			Map.entry(50, "minecraft:flame"), Map.entry(51, "mite:arrow_recovery"),
			Map.entry(80, "mite:stun"), Map.entry(81, "mite:fishing_fortune"),
			Map.entry(82, "mite:fertility"), Map.entry(83, "mite:tree_felling"),
			Map.entry(84, "mite:vampiric"), Map.entry(85, "mite:speed"),
			Map.entry(86, "mite:regeneration"), Map.entry(87, "mite:free_action"),
			Map.entry(88, "mite:quickness"), Map.entry(89, "mite:true_flight"),
			Map.entry(90, "mite:poison"), Map.entry(91, "mite:disarming"),
			Map.entry(92, "mite:piercing"), Map.entry(93, "mite:harvesting"),
			Map.entry(94, "mite:butchering"), Map.entry(95, "mite:endurance"));

	/**
	 * 把附魔书载荷（R196 id/level）写入现代 stored-enchantment 数据（`DataComponents.STORED_ENCHANTMENTS`）。
	 * R196 id 未映射到端口附魔时不写（记录未完成，不回退默认）。等级**直接保存**抽样值（不按 getMaxLevel 夹取）。
	 *
	 * @param enchantments 生产为 {@code level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)}（便于离线 fixture 注入）
	 */
	public static void applyBookEnchantment(net.minecraft.core.HolderGetter<net.minecraft.world.item.enchantment.Enchantment> enchantments,
			net.minecraft.world.item.ItemStack stack, MiteUnderworldLoot.BookRoll book) {
		String name = ENCHANT_NAMES.get(book.enchantId());
		if (name == null) {
			return;
		}
		net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key =
				net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT,
						Identifier.parse(name));
		var holder = enchantments.getOrThrow(key);
		// canonical xo.a:88-93 直接写入抽样等级；现代 ItemEnchantments.Mutable.set 仅限制 1..255、LEVEL_CODEC 亦 1..255，
		// 无按具体附魔 getMaxLevel 的截断 → 直接保存 book.level()，不夹取（Astra r19 P1）。
		net.minecraft.world.item.enchantment.ItemEnchantments.Mutable mutable =
				new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
						net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
		mutable.set(holder, book.level());
		stack.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, mutable.toImmutable());
	}

	/**
	 * canonical {@code ye.applyRandomItemStackDamageForChest:978-989} 的现代等价：
	 * {@code if (isDamageable) { fraction = hasMaterial(rusted_iron) ? (int)(3.0+Math.random()*7.0) : (int)(Math.random()*7.0);
	 * damage = maxDamage*fraction/10; if (damage>=maxDamage) damage=maxDamage-1; setItemDamage(damage); }}
	 *
	 * <p>{@code hasMaterial(akc.rusted_iron)} 的端口等价 = 物品注册名以 {@code rusted_iron_} 开头
	 * （R196 名 = 材质_类型；端口在 {@code MiteAchievementGrant}/{@code MiteCraftingDifficulty} 亦用同一约定）。
	 * **注意**：canonical 用 {@code Math.random()}（全局），不在世界生成 Random 流内；写序保持 {@code mk:119-133}
	 * （先损伤后写槽），且末尾 unique/签名条目**不损伤**（{@code mk:138-141}）。
	 */
	public static void applyRandomItemStackDamageForChest(net.minecraft.world.item.ItemStack stack) {
		if (stack == null || !stack.isDamageableItem()) {
			return;
		}
		int maxDamage = stack.getMaxDamage();
		if (maxDamage <= 0) {
			return;
		}
		int fraction = isRustedIron(stack)
				? (int) (3.0 + Math.random() * 7.0)
				: (int) (Math.random() * 7.0);
		int damage = maxDamage * fraction / 10;
		if (damage >= maxDamage) {
			damage = maxDamage - 1;
		}
		stack.setDamageValue(damage);
	}

	/** canonical {@code ye.hasMaterial(akc.rusted_iron)}；端口按注册名 {@code rusted_iron_<type>} 判定。 */
	private static boolean isRustedIron(net.minecraft.world.item.ItemStack stack) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()
				.startsWith("rusted_iron_");
	}
}
