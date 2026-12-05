package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MITE 工具/武器注册（4 材质 × 镐/斧/锹/锄/剑）。
 * 出处：MITE 的 {@code pickaxeCopper/swordSilver/...}；耐久参考 R118。
 * 工具材质暂用相近的原版 {@link ToolMaterial} 占位。
 */
public final class MiteTools {
	private MiteTools() {
	}

	public static final Map<String, Item> TOOLS = new LinkedHashMap<>();

	/** Registered xj family; xv fishing rods and ws carrot rods extend yc directly. */
	public static boolean isXjTool(Item item) {
		return TOOLS.containsValue(item)
				&& !(item instanceof net.minecraft.world.item.FishingRodItem)
				&& !(item instanceof MiteCarrotOnAStickItem);
	}

	/**
	 * 类型名是否归入「工具与实用」页（创造栏接线用，见 {@code MiteModClient}）。
	 *
	 * <p>适配说明：R196（1.6.4）只有一个「工具」页（{@code CreativeTabs.tabTools}），26.3 拆为
	 * 「工具与实用（TOOLS_AND_UTILITIES）」与「战斗（COMBAT）」；此处按 R196 的类归属语义归类：
	 * 镐/斧/锹/锄（{@code ItemTool}）与 MITE 的斧类/铲类衍生（{@code hatchet}/{@code mattock}）→ 工具；
	 * 剑/小刀/匕首/战斧/战锤/镰刀（武器类）→ 战斗。
	 */
	public static boolean isUtilityType(String name) {
		int i = name.lastIndexOf('_');
		String type = i >= 0 ? name.substring(i + 1) : name;

		return switch (type) {
			case "pickaxe", "axe", "shovel", "hoe", "hatchet", "mattock" -> true;
			default -> false;
		};
	}

	/**
	 * 现代 {@code ToolMaterial} 仅用于提供攻击/附魔等组件属性；**R196 的挖掘速度与等级不再依赖其 tag/speed**，
	 * 而由 {@link MiteToolStats}（{@code xj.java:56-155}、{@code akc.java:17-32}）经 {@code ItemStackToolMixin}
	 * 统一判定：材质等级铜/银 2、古金属 3、秘银 4、艾德曼 5（{@code akc.setMetal} 恒置 metal，
	 * {@code xj.getMaterialHarvestLevel:60-64}），速度 = 4.0 × 材质效率。
	 * 此处 tag/speed 保留占位，实际查询以 {@code /mitetool <block>} 为准。
	 */
	private static final Map<String, ToolMaterial> MATERIALS = Map.of(
			"copper", new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, 1, 1.0F, 3.0F, 30, ItemTags.COPPER_TOOL_MATERIALS),
			"silver", new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, 1, 1.0F, 3.0F, 30, ItemTags.IRON_TOOL_MATERIALS),
			"mithril", new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1, 1.0F, 5.0F, 100, ItemTags.DIAMOND_TOOL_MATERIALS),
			"adamantium", new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1, 1.0F, 6.0F, 40, ItemTags.NETHERITE_TOOL_MATERIALS),
			"ancient_metal", new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 1, 1.0F, 4.0F, 40, ItemTags.IRON_TOOL_MATERIALS),
			"rusted_iron", new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, 1, 1.0F, 2.0F, 1, ItemTags.IRON_TOOL_MATERIALS),
			"gold", new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, 1, 1.0F, 2.0F, 50, ItemTags.GOLD_TOOL_MATERIALS),
			"iron", new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 1, 1.0F, 4.0F, 30, ItemTags.IRON_TOOL_MATERIALS));

	private static final List<String> TOOL_TYPES = List.of(
			"pickaxe", "axe", "shovel", "hoe", "sword",
			"knife", "dagger", "battleaxe", "warhammer", "scythe", "hatchet", "mattock");

	/**
	 * R196 {@code yc} 的**新增**工具物品（id ≥ 700）逐材质清单；铁/金的镐/锹/斧/锄/剑仍是原版物品 id
	 * （{@code yc.i}/{@code yc.s}/{@code yc.K}/{@code yc.J}/{@code yc.L}/{@code yc.T} = 原版 iron/golden 工具），
	 * 只在 {@code aal}/{@code aam} 里以 MITE 图形重注册配方，故 MITE 物品仅这些类型。
	 */
	private static final List<String> MITE_ONLY_TYPES = List.of(
			"knife", "dagger", "battleaxe", "warhammer", "hatchet", "mattock", "scythe");

	private static final Map<String, List<String>> MATERIAL_TYPES = Map.of(
			"copper", TOOL_TYPES,
			"silver", TOOL_TYPES,
			"mithril", TOOL_TYPES,
			"adamantium", TOOL_TYPES,
			"ancient_metal", TOOL_TYPES,
			"rusted_iron", TOOL_TYPES,
			"gold", MITE_ONLY_TYPES,
			"iron", MITE_ONLY_TYPES);

	/** R196 材质耐久（{@code akc.EnumEquipmentMaterial.durability}）。 */
	private static final Map<String, Integer> MATERIAL_DURABILITY = Map.of(
			"copper", 4,
			"silver", 4,
			"mithril", 64,
			"adamantium", 256,
			"ancient_metal", 16,
			"rusted_iron", 4,
			"gold", 4,
			"iron", 8);

	/** R196 各工具部件数（{@code getNumComponentsForDurability}）：
	 * 镐/斧 3、锄/剑/镰 2、锹/小刀/匕首 1、战斧 4、战锤 5。
	 */
	private static final Map<String, Integer> COMPONENTS = Map.ofEntries(			Map.entry("pickaxe", 3),
			Map.entry("axe", 3),
			Map.entry("shovel", 1),
			Map.entry("hoe", 2),
			Map.entry("sword", 2),
			Map.entry("knife", 1),
			Map.entry("dagger", 1),
			Map.entry("battleaxe", 4),
			Map.entry("warhammer", 5),
			Map.entry("scythe", 2),
			Map.entry("hatchet", 1),   // ItemHatchet.getNumComponentsForDurability:28-30
			Map.entry("mattock", 4));  // ItemMattock.getNumComponentsForDurability:22-24

	/** R196 {@code xj.getNumComponentsForDurability()}：按工具类型取部件数（供修复费用等复用）。 */
	public static int components(String type) {
		return COMPONENTS.getOrDefault(type, 1);
	}

	/** R196 材质攻击（{@code akc.getDamageVsEntity}）：铜/银 3、古金属 4、秘银 5、艾德曼 6、铁 4、金 2。 */
	private static final Map<String, Integer> MATERIAL_DAMAGE = Map.of(
			"copper", 3,
			"silver", 3,
			"mithril", 5,
			"adamantium", 6,
			"ancient_metal", 4,
			"rusted_iron", 2,
			"gold", 2,
			"iron", 4);

	/** R196 材质附魔能力（{@code EnumEquipmentMaterial.enchantability}）：铁 30、金 50、古金属 40、秘银 100、艾德曼 40。 */
	private static final Map<String, Integer> MATERIAL_ENCHANTABILITY = Map.of(
			"copper", 30,
			"silver", 30,
			"mithril", 100,
			"adamantium", 40,
			"ancient_metal", 40,
			"rusted_iron", 0,
			"gold", 50,
			"iron", 30);

	/** R196 各工具基础攻击（{@code getBaseDamageVsEntity}）：镐 2、斧 3、锹/锄/镰 1、剑 4、小刀 1、匕首 2、战斧 4、战锤 2。 */
	private static final Map<String, Integer> BASE_DAMAGE = Map.ofEntries(
			Map.entry("pickaxe", 2),
			Map.entry("axe", 3),
			Map.entry("shovel", 1),
			Map.entry("hoe", 1),
			Map.entry("sword", 4),
			Map.entry("knife", 1),
			Map.entry("dagger", 2),
			Map.entry("battleaxe", 4),
			Map.entry("warhammer", 2),
			Map.entry("scythe", 1),
			Map.entry("hatchet", 2),   // ItemHatchet.getBaseDamageVsEntity:18-20 = axe 3 - 1
			Map.entry("mattock", 1));  // ItemMattock extends ItemShovel, no damage override

	/**
	 * R196 钓竿族附魔能力（真源 {@code EnumEquipmentMaterial.enchantability}；canonical yc:87/431-436/452/457
	 * 把 9 款竿分别绑到材质）：flint 0 / obsidian 0 / copper 30 / silver 30 / gold 50 / iron 30 / mithril 100 /
	 * adamantium 40 / ancient_metal 40。**注册与守卫共用本表**（b11.6：iron_fishing_rod 曾误记 0）。
	 */
	public static final Map<String, Integer> FISHING_ROD_ENCHANTABILITY = Map.ofEntries(
			Map.entry("flint_fishing_rod", 0),
			Map.entry("obsidian_fishing_rod", 0),
			Map.entry("copper_fishing_rod", 30),
			Map.entry("silver_fishing_rod", 30),
			Map.entry("gold_fishing_rod", 50),
			Map.entry("iron_fishing_rod", 30),
			Map.entry("mithril_fishing_rod", 100),
			Map.entry("adamantium_fishing_rod", 40),
			Map.entry("ancient_metal_fishing_rod", 40));

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("mite", path);
	}

	public static void register() {
		MiteStartingTools.register();
		for (Map.Entry<String, ToolMaterial> entry : MATERIALS.entrySet()) {
			String materialName = entry.getKey();
			ToolMaterial material = entry.getValue();

			for (String type : MATERIAL_TYPES.get(materialName)) {
				String name = materialName + "_" + type;
				ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
				Item.Properties properties = new Item.Properties().setId(itemKey);

				// xj.java:48/290-293：getCombinedDamageVsEntity() = 基础攻击 + 材质攻击；
				// 现代 ATTACK_DAMAGE = baseline + material.attackDamageBonus，且材质 attackDamageBonus 已设为 R196 材质攻击，
				// 故 baseline 即 R196 基础攻击。
				float baseline = BASE_DAMAGE.get(type);

				switch (type) {
					case "pickaxe", "warhammer" -> properties.pickaxe(material, baseline, -2.8F);
					case "axe", "battleaxe", "hatchet" -> properties.axe(material, baseline, -3.1F);
					case "shovel" -> properties.shovel(material, baseline, -3.0F);
					// R196 ItemMattock extends ItemShovel（掘地如锹），但 onItemRightClick:32-41 → yb.tryTillSoil（仅 face TOP 翻土）。
					// 现代翻土 = BLOCK_TRANSFORMER 数据（hoe.json：disallowed_faces 非 top ⇒ 等价 face.isTop()；产出 farmland、damage 50）。
					// 故马特克 = **锹工具属性 + 锄 transformer**；R196 无路径方块（1.9+）⇒ 不保留现代 makePath。
					case "mattock" -> properties.shovel(material, baseline, -3.0F)
							.delayedComponent(net.minecraft.core.component.DataComponents.BLOCK_TRANSFORMER,
									context -> context.getOrThrow(net.minecraft.world.item.component.BlockTransformers.HOE));
					case "hoe" -> properties.hoe(material, baseline, -3.0F);
					// R196 ItemScythe **无** onItemRightClick（不翻土）：canonical 只有 yb(锄) 自己的 onItemRightClick:84
					// 与 ItemMattock:38 调 yb.tryTillSoil ⇒ 镰刀只给工具属性（与 properties.hoe 同材质/同挖掘标签），**不挂** HOE transformer。
					case "scythe" -> properties.tool(material,
							net.minecraft.tags.BlockTags.MINEABLE_WITH_HOE, baseline, -3.0F, 0.0F);
					case "sword", "knife", "dagger" -> properties.sword(material, baseline, -2.4F);
					default -> {
					}
				}

				// xj.java:38-39：耐久 = 4.0 × 部件数 × 材质耐久 × 100；在 pickaxe/axe/… 之后覆写为 R196 精确值。
				properties.durability(4 * COMPONENTS.get(type) * MATERIAL_DURABILITY.get(materialName) * 100);
				// EnumEquipmentMaterial.enchantability：覆写附魔能力为 R196 值。
				// 现代 Item.Properties.enchantable 要求 >0（Enchantable:22 抛错）；R196 rusted_iron=0 时
				// 按 MiteStartingTools 同法：先由 ToolMaterial 提供正值，再移除 ENCHANTABLE 组件以还原 0。
				if (MATERIAL_ENCHANTABILITY.get(materialName) > 0) {
					properties.enchantable(MATERIAL_ENCHANTABILITY.get(materialName));
				} else {
					properties.component(net.minecraft.core.component.DataComponents.ENCHANTABLE, null);
				}

				Item item = new Item(properties);
				Registry.register(BuiltInRegistries.ITEM, itemKey, item);
				TOOLS.put(name, item);
			}
		}

		// R196 xv 钓竿 / yx 剪刀：结构宝箱（地牢 `MiteDungeonLoot`、村庄商店 `MiteVillageStore`）引用其物品身份。
		// 仅注册物品（现代 FishingRodItem/ShearsItem 承接既有兼容 mixin）；完整 R196 钓鱼/剪毛数值属后续主线。
		// xv:11 耐久 = (int)(2.0F*material.durability + (flint?1:0))；yx 部件 2 → 耐久 = 4*2*material.durability*100。
		fishingRod("flint_fishing_rod", 1);
		fishingRod("obsidian_fishing_rod", 2);
		fishingRod("copper_fishing_rod", 4);
		fishingRod("silver_fishing_rod", 4);
		fishingRod("gold_fishing_rod", 4);
		fishingRod("iron_fishing_rod", 8);
		fishingRod("mithril_fishing_rod", 64);
		fishingRod("adamantium_fishing_rod", 256);
		// R196 yx 剪刀（`shears<Metal>`，铁=原版 minecraft:shears）：耐久 = 4 × 部件2 × durability × 100；
		// 效率 4.0、基础攻击 0、reach +0.5、tool type "shears"。铜/银/金 3200、锈铁 3200、古金属 12800、秘银 51200、艾德曼 204800。
		shears("copper_shears", 4, 30);
		shears("silver_shears", 4, 30);
		shears("gold_shears", 4, 50);
		shears("rusted_iron_shears", 4, 0);
		shears("mithril_shears", 64, 100);
		shears("adamantium_shears", 256, 40);
		shears("ancient_metal_shears", 16, 40);

		// R196 ws 胡萝卜钓竿族 9 款（canonical ws.java:7/10、yc:158/437-442/453/458 + RecipesMITE 79-91）：
		// 共用 vanilla `carrot_on_a_stick` 图标（禁自造贴图）；堆叠 1、耐久 25；附魔能力 = yc.c()=0
		// （ws 未覆写 getMaterialForEnchantment/c ⇒ 不可附魔，勿按材质取 30）。铁款 = 原版
		// `minecraft:carrot_on_a_stick`（yc:158 id142）。配方 = 同材质钓竿 + 胡萝卜（难度 40）。
		carrotOnAStick("flint_carrot_on_a_stick", "flint_fishing_rod");
		carrotOnAStick("obsidian_carrot_on_a_stick", "obsidian_fishing_rod");
		carrotOnAStick("copper_carrot_on_a_stick", "copper_fishing_rod");
		carrotOnAStick("silver_carrot_on_a_stick", "silver_fishing_rod");
		carrotOnAStick("gold_carrot_on_a_stick", "gold_fishing_rod");
		// GD-8（GM roll13 04:0x 选项(a)）：R196 铁款 COS（`yc:158 carrotOnAStickIron = ws(142, akc.f)`）原由**原版**
		// `minecraft:carrot_on_a_stick` 承载；移除该原版同名物后须由自有件承载 ⇒ 新注册 mite 件（保 R196 9 款）。
		carrotOnAStick("iron_carrot_on_a_stick", "iron_fishing_rod");
		carrotOnAStick("mithril_carrot_on_a_stick", "mithril_fishing_rod");
		carrotOnAStick("adamantium_carrot_on_a_stick", "adamantium_fishing_rod");
		carrotOnAStick("ancient_metal_carrot_on_a_stick", "ancient_metal_fishing_rod");
	}

	private static void carrotOnAStick(String name, String rodName) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		// ws.java:10 this.e(25) / this.d(1)；无 ENCHANTABLE（canonical ws.c() = yc.c() = 0）。
		Item item = new MiteCarrotOnAStickItem(() -> BuiltInRegistries.ITEM.getValue(id(rodName)), new Item.Properties().setId(key).durability(25));
		Registry.register(BuiltInRegistries.ITEM, key, item);
		TOOLS.put(name, item);
	}

	private static void fishingRod(String name, int materialDurability) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		int durability = (int) (2.0F * materialDurability + ("flint_fishing_rod".equals(name) ? 1 : 0));
		Item.Properties properties = new Item.Properties().setId(key).durability(durability);
		// 附魔能力真源 = 本表（R196 EnumEquipmentMaterial.enchantability），iron=30（b11.6 修）。
		int enchantability = FISHING_ROD_ENCHANTABILITY.get(name);
		if (enchantability > 0) properties.enchantable(enchantability);
		Item item = new net.minecraft.world.item.FishingRodItem(properties);
		Registry.register(BuiltInRegistries.ITEM, key, item);
		TOOLS.put(name, item);
	}

	private static void shears(String name, int materialDurability, int enchantability) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		Item.Properties properties = new Item.Properties().setId(key).durability(800 * materialDurability);
		if (enchantability > 0) properties.enchantable(enchantability);
		Item item = new net.minecraft.world.item.ShearsItem(properties);
		Registry.register(BuiltInRegistries.ITEM, key, item);
		TOOLS.put(name, item);
	}
}
