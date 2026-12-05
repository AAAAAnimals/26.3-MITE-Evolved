package com.mite.content;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * R196 箭（{@code ItemArrow}）10 材质。出处：{@code ItemArrow.java:5-73}。
 *
 * <p>{@code material_types = {flint,obsidian,copper,silver,rusted_iron,gold,iron,mithril,adamantium,ancient_metal}}；
 * {@code getDamage() = 0.5F + getMaterialDamageVsEntity()×0.5F}（{@code akc.getDamageVsEntity}：
 * flint1/obsidian2/rusted_iron2/copper3/silver3/gold2/iron4/ancient_metal4/mithril5/adamantium6 →
 * 箭伤害 1.0/1.5/2.0/2.5/3.0/3.5）；
 * {@code getChanceOfRecovery()}：flint0.3/obsidian0.4/copper0.6/silver0.6/rusted_iron0.5/gold0.5/iron0.7/mithril0.8/ancient_metal0.8/adamantium0.9。
 *
 * <p>贴图取自 R196 原包 {@code assets/minecraft/textures/items/arrows/<material>_arrow.png}。
 * 弓接纳：物品挂到 {@code #minecraft:arrows} 标签（现代 {@code ProjectileWeaponItem.ARROW_ONLY}）。
 * 箭实体伤害由 {@code com.mite.mixin.ArrowBaseDamageMixin} 以本类 {@link #arrowDamage} 覆盖现代 {@code baseDamage}。
 */
public final class MiteArrows {
	private MiteArrows() {
	}

	public static final Map<String, Item> ARROWS = new LinkedHashMap<>();

	/** R196 {@code ItemArrow.material_types:5-7} 顺序。 */
	public static final String[] MATERIALS = {
			"flint", "obsidian", "copper", "silver", "rusted_iron", "gold", "iron", "mithril", "adamantium",
			"ancient_metal"
	};

	/** material → {@code akc.getDamageVsEntity()}（箭材质伤害）。 */
	private static final Map<String, Float> MATERIAL_DAMAGE = Map.ofEntries(
			Map.entry("flint", 1.0F), Map.entry("obsidian", 2.0F), Map.entry("rusted_iron", 2.0F),
			Map.entry("copper", 3.0F), Map.entry("silver", 3.0F), Map.entry("gold", 2.0F),
			Map.entry("iron", 4.0F), Map.entry("ancient_metal", 4.0F), Map.entry("mithril", 5.0F),
			Map.entry("adamantium", 6.0F));

	/** material → {@code ItemArrow.getChanceOfRecovery()}。 */
	private static final Map<String, Float> RECOVERY = Map.ofEntries(
			Map.entry("flint", 0.3F), Map.entry("obsidian", 0.4F), Map.entry("copper", 0.6F),
			Map.entry("silver", 0.6F), Map.entry("rusted_iron", 0.5F), Map.entry("gold", 0.5F),
			Map.entry("iron", 0.7F), Map.entry("mithril", 0.8F), Map.entry("ancient_metal", 0.8F),
			Map.entry("adamantium", 0.9F));

	public static void register() {
		for (String material : MATERIALS) {
			String name = material + "_arrow";
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM,
					Identifier.fromNamespaceAndPath("mite", name));
			Item item = new Item(new Item.Properties().setId(key));
			Registry.register(BuiltInRegistries.ITEM, key, item);
			ARROWS.put(name, item);
		}
	}

	/**
	 * 按族名取已注册的 MITE 箭物品（{@code null} 表示该族不存在）。
	 *
	 * <p>canonical 的箭物品是常量（{@code yc.arrowFlint} 等，{@code yc.java:271-282}），端口把它们注册成
	 * {@code mite:<material>_arrow}，因此"创造模式取一支燧石箭"需要一个按族名取物品的入口：canonical
	 * {@code wp:111-113} 在创造模式下直接写 {@code player.nocked_arrow = yc.arrowFlint}，即
	 * {@code ItemArrow.material_types[0]}（{@code ItemArrow.java:5-7,28-30}），本方法以
	 * {@link #MATERIALS} 的 0 号对齐同一支箭。
	 *
	 * @param material 族名，取值见 {@link #MATERIALS}
	 * @return 该族的箭物品；未知族名返回 {@code null}
	 */
	public static Item item(String material) {
		return material == null ? null : ARROWS.get(material + "_arrow");
	}

	private static String materialOf(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null || !"mite".equals(id.getNamespace()) || !id.getPath().endsWith("_arrow")) {
			return null;
		}

		String material = id.getPath().substring(0, id.getPath().length() - "_arrow".length());
		return MATERIAL_DAMAGE.containsKey(material) ? material : null;
	}

	/** 是否 MITE 箭（10 材质之一）。 */
	public static boolean isMiteArrow(ItemStack stack) {
		return materialOf(stack) != null;
	}

	/** 箭材质名（如 {@code flint}、{@code ancient_metal}）；非 MITE 箭返回 null。 */
	public static String materialName(ItemStack stack) {
		return materialOf(stack);
	}

	/** R196 {@code ItemArrow.getArrowheadMaterial() == akc.silver}（银箭：对亡灵 ×1.25 等）。 */
	public static boolean isSilver(ItemStack stack) {
		return "silver".equals(materialOf(stack));
	}

	/** R196 {@code ItemArrow.getDamage():71-73}：{@code 0.5F + 材质伤害 × 0.5F}；非 MITE 箭返回 0。 */
	public static float arrowDamage(ItemStack stack) {
		String material = materialOf(stack);
		return material == null ? 0.0F : 0.5F + MATERIAL_DAMAGE.get(material) * 0.5F;
	}

	/** R196 {@code ItemArrow.getChanceOfRecovery():32-52}；非 MITE 箭返回 0。 */
	public static float recoveryChance(ItemStack stack) {
		String material = materialOf(stack);
		return material == null ? 0.0F : RECOVERY.get(material);
	}
}
