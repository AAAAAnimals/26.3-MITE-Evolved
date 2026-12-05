package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;

/** 02开局工具：yc.knifeFlint/hatchetFlint，ItemKnife/ItemHatchet及xj。
 * 400耐久=4F×1组件×flint durability1F×100F；材料攻击1，刀基础1/短柄斧基础2。
 * 采掘效率/等级/消耗由MiteToolStats统一接管。配方及原料获取链仍在接入。
 */
public final class MiteStartingTools {
	private MiteStartingTools() { }
	public static void register() {
		ToolMaterial material = new ToolMaterial(BlockTags.INCORRECT_FOR_WOODEN_TOOL,
				400, 1.25F, 1.0F, 1, ItemTags.STONE_TOOL_MATERIALS);
		for (String type : new String[]{"knife", "hatchet", "shovel", "axe"}) {
			String name = "flint_" + type;
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", name));
			Item.Properties properties = new Item.Properties().setId(key);
			if (type.equals("knife")) properties.sword(material, 1.0F, -2.4F);
			else if (type.equals("shovel")) properties.shovel(material, 1.0F, -3.0F);
			else properties.axe(material, type.equals("axe") ? 3.0F : 2.0F, -3.1F);
			// Modern tool helpers require a positive temporary value. Removing the
			// component before registration preserves flint's zero enchantability.
			properties.component(DataComponents.ENCHANTABLE, null);
			// ya.getNumComponentsForDurability=3；ItemShovel/ItemHatchet=1。
			properties.durability(type.equals("axe") ? 1200 : 400);
			Item item = Registry.register(BuiltInRegistries.ITEM, key, new Item(properties));
			MiteTools.TOOLS.put(name, item);
		}

		// R196 yc.cudgelWood(ItemCudgel, id768)/yc.clubWood(ItemClub, id769)：木质初期工具/武器。
		// 配方见 aam.java：cudgel=木板+木棍("X","#")；club=木板×2+木棍(melee_weapons 剑形 "?","?","/")。
		// akc.d(wood)：EnumEquipmentMaterial.wood(0.5F,10) → xj.getMultipliedDurability=4×部件×0.5×100：
		// cudgel 部件1=200、club 部件2=400；akc.getDamageVsEntity(wood)=0，基础攻击 cudgel 1/club 2。
		// 挖掘速度/有效性/掉落由 MiteToolStats 接管（ItemStackToolMixin）；格挡/reach/攻击消耗属后续主线。
		ToolMaterial wood = new ToolMaterial(BlockTags.INCORRECT_FOR_WOODEN_TOOL,
				200, 1.0F, 0.0F, 10, ItemTags.STONE_TOOL_MATERIALS);
		woodTool("wood_cudgel", wood, 1.0F, 200);
		woodTool("wood_club", wood, 2.0F, 400);

		// R196 yc.knifeObsidian/shovelObsidian/hatchetObsidian/axeObsidian（ItemKnife/ItemShovel/ItemHatchet/ya）。
		// akc.obsidian：EnumEquipmentMaterial.obsidian(2.0F,0) → 耐久=4×部件×2.0×100（刀/锹/短柄斧 800、斧 2400）；
		// 等级=xj:60-64 min3 非金属→2、效率 xj:75-77 =1.5、材质攻击 akc.getDamageVsEntity(obsidian)=2。
		// 配方见 aam:299-303 / aal:263-268（黑曜石+木棍+线/筋），图形与燧石同。
		ToolMaterial obsidian = new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL,
				800, 1.5F, 2.0F, 1, ItemTags.STONE_TOOL_MATERIALS);
		toolLike("obsidian_knife", obsidian, "knife", 1.0F, 800, 0);
		toolLike("obsidian_shovel", obsidian, "shovel", 1.0F, 800, 0);
		toolLike("obsidian_hatchet", obsidian, "hatchet", 2.0F, 800, 0);
		toolLike("obsidian_axe", obsidian, "axe", 3.0F, 2400, 0);

		// R196 yc.u = ItemShovel(13, akc.d) "shovelWood"（aal 工具表 shovel 行 wood 列，木板+2木棍）。
		// akc.d(wood) 0.5F → 耐久 4×1×0.5×100=200；等级0/效率1.0；附魔 EnumEquipmentMaterial.wood=10；用原版贴图。
		toolLike("wood_shovel", wood, "shovel", 1.0F, 200, 10);
	}

	/** 以现代工具 helper 提供攻击/附魔组件；R196 数值由 {@link MiteToolStats} 统一接管。 */
	private static void toolLike(String name, ToolMaterial material, String type, float damage, int durability, int enchant) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", name));
		Item.Properties properties = new Item.Properties().setId(key);
		switch (type) {
			case "knife" -> properties.sword(material, damage, -2.4F);
			case "shovel" -> properties.shovel(material, damage, -3.0F);
			default -> properties.axe(material, damage, -3.1F);
		}
		if (enchant > 0) properties.enchantable(enchant);
		else properties.component(DataComponents.ENCHANTABLE, null);
		properties.durability(durability);
		Item item = Registry.register(BuiltInRegistries.ITEM, key, new Item(properties));
		MiteTools.TOOLS.put(name, item);
	}

	private static void woodTool(String name, ToolMaterial material, float damage, int durability) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("mite", name));
		Item.Properties properties = new Item.Properties().setId(key).sword(material, damage, -2.4F)
				.durability(durability).enchantable(10);
		Item item = Registry.register(BuiltInRegistries.ITEM, key, new Item(properties));
		MiteTools.TOOLS.put(name, item);
	}
}
