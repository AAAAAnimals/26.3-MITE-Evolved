package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.enchantment.Enchantable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MITE 护甲注册（4 材质 × 头盔/胸甲/护腿/靴子）。
 * 出处：MITE 的 {@code helmetCopper/chestplateSilver/...}。
 *
 * <p>护甲材质暂用相近的原版材质占位；MITE 的**固定减伤**（R32/R127）后续单独实现。
 * 资源由 {@code reference/gen_mite_armor.ps1} 生成。
 */
public final class MiteArmor {
	private MiteArmor() {
	}

	public static final Map<String, Item> ARMOR = new LinkedHashMap<>();

	private static final List<Object[]> MATERIALS = List.of(
			new Object[]{"copper", ArmorMaterials.COPPER},
			new Object[]{"silver", ArmorMaterials.IRON},
			new Object[]{"gold", ArmorMaterials.GOLD},
			new Object[]{"rusted_iron", ArmorMaterials.COPPER},
			new Object[]{"mithril", ArmorMaterials.DIAMOND},
			new Object[]{"adamantium", ArmorMaterials.NETHERITE},
			new Object[]{"ancient_metal", ArmorMaterials.NETHERITE}
	);

	private static final List<Object[]> TYPES = List.of(
			new Object[]{"helmet", ArmorType.HELMET},
			new Object[]{"chestplate", ArmorType.CHESTPLATE},
			new Object[]{"leggings", ArmorType.LEGGINGS},
			new Object[]{"boots", ArmorType.BOOTS}
	);

	/**
	 * R196 材质耐久（{@code akc.EnumEquipmentMaterial.durability}）：铜/银/金 4、铁 8、古金属 16、
	 * 秘银 64、艾德曼 256。
	 */
	private static final Map<String, Integer> MATERIAL_DURABILITY = Map.of(
			"copper", 4,
			"silver", 4,
			"gold", 4,
			"rusted_iron", 4,
			"mithril", 64,
			"adamantium", 256,
			"ancient_metal", 16);

	/** R196 护甲部件数（{@code ItemHelmet=5, ItemCuirass=8, ItemLeggings=7, ItemBoots=4}）。 */
	private static final Map<String, Integer> COMPONENTS = Map.of(
			"helmet", 5,
			"chestplate", 8,
			"leggings", 7,
			"boots", 4);

	/** R196 {@code wh.getNumComponentsForDurability()}：按盔甲类型取部件数（供修复费用等复用）。 */
	public static int components(String type) {
		return COMPONENTS.getOrDefault(type, 1);
	}

	/** R196 材质附魔能力（{@code EnumEquipmentMaterial.enchantability}）：铜/银 30、古金属 40、秘银 100、艾德曼 40。 */
	private static final Map<String, Integer> MATERIAL_ENCHANTABILITY = Map.of(
			"copper", 30,
			"silver", 30,
			"gold", 50,
			"rusted_iron", 0,
			"mithril", 100,
			"adamantium", 40,
			"ancient_metal", 40);

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("mite", path);
	}

	/**
	 * R196 附魔能力 → 26.3 {@code DataComponents.ENCHANTABLE}。
	 *
	 * <p>26.3 的 {@code Enchantable} 值域为正整数（{@code Enchantable.<init>} 对 {@code <= 0} 抛
	 * {@code IllegalArgumentException}），而 R196 {@code rusted_iron} 的 {@code enchantability} 为 0；
	 * 组件缺省时 {@code MiteEnchantTable.getItemEnchantability} 返回 0，故 0 值不设组件（与
	 * {@code MiteStartingTools} 的显式清除同义），语义与 R196 一致。
	 */
	private static Enchantable miteEnchantable(String materialName) {
		int value = MATERIAL_ENCHANTABILITY.get(materialName);
		return value > 0 ? new Enchantable(value) : null;
	}

	/**
	 * R196 护甲穿戴层贴图：取自 R196 资源包 {@code assets/minecraft/textures/models/armor/<material>_layer_1/2.png}
	 * （已抽取为 {@code assets/mite/textures/entity/equipment/humanoid[_leggings]/<asset>.png}）。
	 * 现代穿戴层由 {@code minecraft:equipment_asset} 注册表项驱动 → 用 {@code mite:<asset>} 覆写
	 * {@code humanoidArmor} 写入的 {@code EQUIPPABLE} 组件（其余字段保持原版材质设置）。
	 */
	private static ResourceKey<net.minecraft.world.item.equipment.EquipmentAsset> equipmentAsset(String asset) {
		return ResourceKey.create(EquipmentAssets.ROOT_ID, id(asset));
	}

	/** 用 R196 装备资源覆写 {@code Equippable}（保留原版装备音效/槽位等）。 */
	private static Item.Properties withMiteArmorAsset(Item.Properties properties, ArmorMaterial material,
			ArmorType type, String asset) {
		// R196 护甲**无** ARMOR/ARMOR_TOUGHNESS 属性（wh.getMaterialProtection/getProtectionAfterDamageFactor 固定减伤，
		// 端口由 MiteArmorProtection 承担）⇒ 中立化原版 humanoidArmor 写入的 ATTRIBUTE_MODIFIERS，
		// 以免 tooltip 误出「护甲值 +N／盔甲韧性 +N」（实机问题 ⑦）。
		return properties
				.component(DataComponents.ATTRIBUTE_MODIFIERS,
						net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
				.component(DataComponents.EQUIPPABLE, Equippable.builder(type.getSlot())
						.setEquipSound(material.equipSound())
						.setAsset(equipmentAsset(asset))
						.build());
	}

	public static void register() {
		for (Object[] material : MATERIALS) {
			String materialName = (String) material[0];
			ArmorMaterial armorMaterial = (ArmorMaterial) material[1];

			for (Object[] type : TYPES) {
				String typeName = (String) type[0];
				ArmorType armorType = (ArmorType) type[1];
				// R196 gold "plain" armor = vanilla golden armor (yc.an/ao/ap/aq ids 58-61, akc.gold)
				// -> the port must NOT invent mite:gold_<type> (C6 purge list); gold CHAIN armor stays.
				if (!"gold".equals(materialName)) {
				String name = materialName + "_" + typeName;
				ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
				// wh.java:32-38：耐久 = 部件数 × 材质耐久 × 2（非锁链）。在 humanoidArmor 之后覆写为 R196 精确值。
				int durability = COMPONENTS.get(typeName) * MATERIAL_DURABILITY.get(materialName) * 2;
				Item.Properties props = withMiteArmorAsset(new Item.Properties().setId(itemKey)
						.humanoidArmor(armorMaterial, armorType), armorMaterial, armorType, materialName)
						.durability(durability)
						.component(DataComponents.ENCHANTABLE, miteEnchantable(materialName));
				Item item = new Item(props);
				Registry.register(BuiltInRegistries.ITEM, itemKey, item);
				ARMOR.put(name, item);
				}

				// 链甲（canonical wh:32-34：is_chain_mail 不乘 2 → 耐久 = 部件数 × 材质耐久）。独立身份。
				String chainName = materialName + "_" + typeName + "_chain";
				ResourceKey<Item> chainKey = ResourceKey.create(Registries.ITEM, id(chainName));
				int chainDurability = COMPONENTS.get(typeName) * MATERIAL_DURABILITY.get(materialName);
				Item.Properties chainProps = withMiteArmorAsset(new Item.Properties().setId(chainKey)
						.humanoidArmor(armorMaterial, armorType), armorMaterial, armorType,
						materialName + "_chainmail")
						.durability(chainDurability)
						.component(DataComponents.ENCHANTABLE, miteEnchantable(materialName));
				Item chainItem = new Item(chainProps);
				Registry.register(BuiltInRegistries.ITEM, chainKey, chainItem);
				ARMOR.put(chainName, chainItem);
			}

			// 马铠：canonical `yc.java:174-175`（**铁/金**马铠用**原版**贴图与**原版物品**承载：
			// `minecraft:iron_horse_armor` / `minecraft:golden_horse_armor`，见 `MiteContentRemoval.PORT_REQUIRED_ITEMS`
			// 与 `MiteNetherWorldAdapter:126` 的 `minecraft:` 解析）+ `yc.java:363-367`（copper/silver/mithril/
			// adamantium/ancient_metal 五件自有贴图）= R196 共 **7** 种。
			// ⇒ 端口**不**注册 gold（原版 golden 承载）与 rusted_iron（R196 无此件；用户 2026-10-14 裁决注销）。
			if (!"gold".equals(materialName) && !"rusted_iron".equals(materialName)) {
				String horseName = materialName + "_horse_armor";
				ResourceKey<Item> horseKey = ResourceKey.create(Registries.ITEM, id(horseName));
				Item.Properties horseProps = new Item.Properties().setId(horseKey).horseArmor(armorMaterial)
						.component(DataComponents.EQUIPPABLE, Equippable.builder(net.minecraft.world.entity.EquipmentSlot.BODY)
								// vu:12-18 / rs:819-820: barding is for normal horses (type 0) only.
								.setAllowedEntities(net.minecraft.world.entity.EntityTypes.HORSE)
								.setEquipSound(armorMaterial.equipSound())
								.setAsset(equipmentAsset(materialName))
								.build());
				Item horseArmor = new Item(horseProps);
				Registry.register(BuiltInRegistries.ITEM, horseKey, horseArmor);
				ARMOR.put(horseName, horseArmor);
			}
		}

		// R196 yc.chainCopper/.../chainAncientMetal（ItemChain）：**8 种**金属链，既是链甲的材料（canonical zx 由
		// `wh.getMatchingArmor(..., isChainMail)` 生成链甲配方），也是地牢/村庄宝箱与交易的物品（`ahw`/`aji`/`ub`）。
		for (String chainMetal : new String[]{"copper", "silver", "gold", "iron", "mithril", "adamantium",
				"rusted_iron", "ancient_metal"}) {
			ResourceKey<Item> chainKey = ResourceKey.create(Registries.ITEM, id(chainMetal + "_chain"));
			Registry.register(BuiltInRegistries.ITEM, chainKey, new Item(new Item.Properties().setId(chainKey)));
		}
	}
}
