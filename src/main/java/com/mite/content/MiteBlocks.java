package com.mite.content;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import java.util.Set;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MITE 自身方块/物品注册。出处：MITE 的矿石/金属锭/金属块（1.6.4）。
 * 资源文件由 {@code reference/gen_mite_content.ps1} 生成。
 */
public final class MiteBlocks {
	private MiteBlocks() {
	}

	public static final Map<String, Block> ORES = new LinkedHashMap<>();
	public static final Map<String, Block> METAL_BLOCKS = new LinkedHashMap<>();
	public static final Map<String, Item> INGOTS = new LinkedHashMap<>();

	/**
	 * canonical 砧专属音型：{@code aqz.java:20} {@code r = new arc("stone", 0.3F, 1.0F)}，
	 * 而 {@code arc.java:1-15} 覆写 {@code a()="dig.stone"}、{@code b()="random.anvil_land"}。
	 * 即：破坏/脚步=石头音，**放置音=铁砧落地音**，音量 **0.3**、音调 1.0（现代默认 STONE = 1.0/1.0 + STONE_PLACE）。
	 * 7 种金属砧（{@code aqz:145/229-233/254}）全部 {@code .a(r)} ⇒ 共用此音型。
	 */
	public static final SoundType ANVIL_SOUND = new SoundType(0.3F, 1.0F,
			net.minecraft.sounds.SoundEvents.STONE_BREAK,
			net.minecraft.sounds.SoundEvents.STONE_STEP,
			net.minecraft.sounds.SoundEvents.ANVIL_LAND,
			net.minecraft.sounds.SoundEvents.STONE_HIT,
			net.minecraft.sounds.SoundEvents.STONE_FALL);

	/** R196 花载体（`aqz.aj`=BlockFlowerMulti 的 6 子类型 + `aqz.ai`=蒲公英）→ 端口 `mite:flower_*`（键=名字，如 `rose`/`dandelion`）。 */
	public static final Map<String, Block> FLOWERS = new LinkedHashMap<>();

	/** R196 花卉盆栽载体（`aoj`(140) 的 rose/dandelion + `BlockFlowerPotMulti`(248) 的 6 花种）→ 端口 `mite:potted_*`（键=花名）。 */
	public static final Map<String, Block> POTTED = new LinkedHashMap<>();

	/** 该方块是否为 R196 花（`mite:flower_*`）载体——世界生成/骨粉与各「是否花」消费点共用。 */
	public static boolean isR196Flower(net.minecraft.world.level.block.state.BlockState state) {
		return FLOWERS.containsValue(state.getBlock());
	}

	/** 同上，按方块（`Block`）判定。 */
	public static boolean isR196Flower(Block block) {
		return FLOWERS.containsValue(block);
	}

	/** R196 花载体按名取方块（如 `dandelion`）。 */
	public static Block flower(String name) {
		return FLOWERS.get(name);
	}

	/** R196 花卉盆栽载体（`mite:potted_*`）按花名取方块——工具有效材质（`akc.q`）消费点共用。 */
	public static Block potted(String name) {
		return POTTED.get(name);
	}

	/** 该方块是否为 R196 花卉盆栽载体（`mite:potted_*`）。 */
	public static boolean isR196Potted(Block block) {
		return POTTED.containsValue(block);
	}

	/** R196 {@code EnumEquipmentMaterial} 的 {@code durability}（金属硬度换算基数，顺序同 canonical）。
	 * {@code aqz.setHardnessRelativeToWood(w)} = {@code w × material.durability}；用于金属块(1.2×)/门(0.5×)/栏杆(0.4×)/强箱(1.2×)/铁砧(1.2×)。 */
	public static final Map<String, Integer> METAL_DURABILITY = metalDurability();

	private static Map<String, Integer> metalDurability() {
		Map<String, Integer> map = new LinkedHashMap<>();
		map.put("copper", 4);
		map.put("silver", 4);
		map.put("gold", 4);
		map.put("iron", 8);
		map.put("mithril", 64);
		map.put("adamantium", 256);
		map.put("ancient_metal", 16);
		return map;
	}

	/** canonical {@code aqz.mantleOrCore}（地下世界地幔/核心）。 */
	public static Block MANTLE;

	/** canonical {@code aqz.mantleOrCore} metadata 1（core）；本项目拆为独立方块近似（见 {@code registerMantle} 注释）。 */
	public static Block CORE;
	public static Block ONIONS;
	public static Block ONIONS_DEAD;
	public static Block WHEAT_DEAD;
	public static Block CARROTS_DEAD;
	public static Block POTATOES_DEAD;
	/** R196 apy directional ordinary pumpkin carrier; metadata 0=S,1=W,2=N,3=E. */
	public static Block R196_DIRECTIONAL_PUMPKIN;
	/** R196 apy lit pumpkin carrier (separate block id 91); metadata 0=S,1=W,2=N,3=E. */
	public static Block R196_LIT_DIRECTIONAL_PUMPKIN;

	/** R196 {@code aqz.enchantmentTableEmerald}（id245，绿宝石附魔台，功率 ×2）。 */
	public static Block EMERALD_ENCHANTING_TABLE;

	/** R196 铁砧方块（{@code va} 容器载体）。 */
	public static Block ANVIL_BLOCK;

	/** R196 铁砧方块实体（{@code TileEntityAnvil}：持久化累积损伤）。 */
	public static BlockEntityType<MiteAnvilBlockEntity> MITE_ANVIL_BE;
	/** R196 aqz.H/I: independent flowing/stationary identities; LEVEL carries legacy metadata. */
	public static Block NETHER_LAVA_FLOW;
	public static Block NETHER_LAVA_STILL;
	/** R196 ant metadata=1 (witherwood), distinct from vanilla dead bush metadata=0. */
	public static Block WITHERWOOD;
	/** R196 aoo metadata 2 (nether gravel). */
	public static Block NETHER_GRAVEL;
	/** Shared block entity type for the MITE metal strongboxes (R196 BlockStrongbox). */
	public static BlockEntityType<ChestBlockEntity> MITE_CHEST;
	/** R196 aqz.bq=97, aqs metadata=3 (netherrack monster stone egg). */
	public static Block INFESTED_NETHERRACK;
	/** R196 aqs metadata=4：宿主仍石头，但里面是 Copperspine（铜毒蠹虫）。 */
	public static Block INFESTED_COPPERSPINE;
	/**
	 * 传送门/符文门状态方块：R196 {@code aps} runegate 不是独立 rune_door 方块，而是门框内的 portal 状态
	 * （canonical {@code aps.getRunegateType:305-339}、{@code MitePortalContract}）。
	 * 字段声明曾被误删，仅剩静态块里的赋值 ⇒ 13 处 {@code MiteBlocks.PORTAL} 引用全部编译失败。
	 */
	public static Block PORTAL;
	/**
	 * R196 {@code aqz.runestoneMithril}（legacy id 247）/ {@code aqz.runestoneAdamantium}（legacy id 198）：
	 * 16 符文图案的符文块，runegate 边框四角。canonical {@code BlockRunestone} / {@code aps.getRunegateType:305-339}。
	 */
	public static Block RUNESTONE_MITHRIL;
	public static Block RUNESTONE_ADAMANTIUM;

	/** canonical {@code aqz.a(float):708-709} = {@code (int)(15.0F*0.9F)} = 13。 */
	public static final int MANTLE_LIGHT = 13;

	/** 金属种类（名称, 地图色, 矿石硬度〔-1＝R196 无此矿〕, 金属块硬度）。
	 * canonical {@code aqz}：{@code oreCopper/Silver = .c(2.5F)}、{@code oreMithril = .c(3.5F)}、
	 * {@code oreAdamantium = .c(4.0F)}；{@code block<Metal>} = {@code aph} →
	 * {@code setHardnessRelativeToWood(BlockHardness.log)} = {@code 1.2F × EnumEquipmentMaterial.durability}
	 * （copper/silver 4.0→4.8；ancient_metal 16→19.2；mithril 64→76.8；adamantium 256→307.2）。
	 * **R196 无 {@code oreAncientMetal}**（`aqz`/资源包/`MITE_EN.lang` 皆无；远古金属来自地下世界宝箱
	 * {@code afp.chest_contents_for_underworld:47-71}）→ 不注册该矿石。 */
	public static final List<Object[]> METALS = List.of(
			new Object[]{"copper", MapColor.COLOR_ORANGE, 2.5F, 4.8F},
			new Object[]{"silver", MapColor.COLOR_LIGHT_GRAY, 2.5F, 4.8F},
			new Object[]{"mithril", MapColor.COLOR_LIGHT_BLUE, 3.5F, 76.8F},
			new Object[]{"adamantium", MapColor.COLOR_GREEN, 4.0F, 307.2F},
			new Object[]{"ancient_metal", MapColor.COLOR_GRAY, -1.0F, 19.2F}
	);

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("mite", path);
	}

	private static Block registerBlock(String name, MapColor mapColor, float hardness) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));

		Block block = new Block(BlockBehaviour.Properties.of()
				.setId(blockKey)
				.mapColor(mapColor)
				.strength(hardness, 3.0F)
				.sound(SoundType.STONE)
				.requiresCorrectToolForDrops());

		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey)));
		return block;
	}

	/**
	 * R196 {@code BlockPlant}（花/植物）：十字非实心方块，maxStackSize 32。
	 * canonical {@code BlockPlant:6-13}（形状/堆叠）、{@code BlockPlant:49-51}（isLegalOn = grass/dirt/farmland）、
	 * {@code BlockPlant:19-46}（见天忽略光照门，否则方块光 8..15）——见 {@link MiteFlowerBlock}。
	 */
	private static Block registerFlowerBlock(String name) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));

		// BlockFlowerMulti:61-79 逐子类型箱：0 rose(w0.2,h0.6) / 1 orchid(w0.3,h0.8125) / 2 allium(w0.3,h0.875)
		// / 5 tulip(w0.2,h0.75) / 7 dahlia(w0.2,h0.8125) / 8 daisy(w0.2,h0.8125).
		double[] box = switch (name) {
			case "flower_rose" -> new double[] { 0.2, 0.6 };
			case "flower_orchid" -> new double[] { 0.3, 0.8125 };
			case "flower_allium" -> new double[] { 0.2, 0.875 };
			case "flower_tulip" -> new double[] { 0.2, 0.75 };
			case "flower_dahlia", "flower_daisy" -> new double[] { 0.2, 0.8125 };
			default -> new double[] { 0.2, 0.6 };
		};

		Block block = new MiteFlowerBlock(BlockBehaviour.Properties.of()
				.setId(blockKey)
				.mapColor(MapColor.PLANT)
				.strength(0.0F)
				.sound(SoundType.GRASS)
				.noCollision()
				.instabreak()
				.randomTicks()
				.noOcclusion(), box[0], box[1]);

		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).stacksTo(32)));
		FLOWERS.put(name.substring("flower_".length()), block);
		return block;
	}

	private static Block registerR196Lava(String name) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
		// R196 aqz:44-45,708-709: liquid is replaceable and emits floor(15 * .9) = 13.
		// Host LiquidBlock does not add these Properties itself (Blocks:282-295).
		Block block = new MiteNetherLavaBlock(BlockBehaviour.Properties.of()
				.setId(key).mapColor(MapColor.COLOR_RED).strength(100.0F).noCollision().noLootTable()
				.pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)
				.replaceable().liquid().lightLevel(state -> 13));
		Registry.register(BuiltInRegistries.BLOCK, key, block);
		return block;
	}

	/**
	 * R196 BlockStrongbox: metal chest container sharing one MITE chest block entity type.
	 * 爆炸阻力：canonical {@code aqz.getExplosionResistance(abr):1406-1408} 返回**硬度**（{@code cG}），
	 * 而 {@code b(float):713-715} 是 no-op、{@code BlockStrongbox.java:4-5} 从不调用它
	 * ⇒ 这里的 {@code 3.0F} 是死元数据；端口爆炸本就走硬度路径（{@code R196ExplosionMixin:174-177}）。
	 */
	private static Block registerStrongbox(String name, MapColor mapColor, float hardness) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		Block block = new MiteStrongboxBlock(BlockBehaviour.Properties.of().setId(blockKey)
				.mapColor(mapColor).strength(hardness, 3.0F).sound(SoundType.STONE).requiresCorrectToolForDrops(),
				() -> MITE_CHEST);
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey)));
		return block;
	}

	/**
	 * R196 {@code aqz.runestoneMithril:271-276} / {@code runestoneAdamantium:285-290}：{@code .c(2.4F).b(20.0F)}。
	 * 注意：canonical {@code aqz.b(float):713-715} 是 **no-op**，真正的爆炸阻力是
	 * {@code aqz.getExplosionResistance(abr):1406-1408 = this.cG}（**方块硬度**，此处 2.4F）；
	 * 端口爆炸路径同样以硬度为准（{@code R196ExplosionMixin:174-177/:344-355}），故这里的
	 * {@code 20.0F} 只是死元数据（不参与判定），保留以标明 canonical 的调用链。
	 */
	private static Block registerRunestone(String name, boolean adamantium) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		Block block = new MiteRunestoneBlock(BlockBehaviour.Properties.of().setId(blockKey)
				.mapColor(MapColor.COLOR_PURPLE).strength(2.4F, 20.0F).sound(SoundType.STONE)
				.requiresCorrectToolForDrops(), adamantium);
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
		// R196 ItemRunestone = **单物品 16 metadata 子类型**（图标=子类型、名称追加 magic_names[n]、canBeRenamed=false）。
		// 端口以「16 个物品」表达子类型：基名 = 子类型 0（保持既有配方/引用不变），另注册 `_1.._15`。
		Registry.register(BuiltInRegistries.ITEM, itemKey, runestoneItem(block, itemKey, 0));

		for (int rune = 1; rune <= 15; rune++) {
			ResourceKey<Item> subKey = ResourceKey.create(Registries.ITEM, id(name + "_" + rune));
			Registry.register(BuiltInRegistries.ITEM, subKey, runestoneItem(block, subKey, rune));
		}

		return block;
	}

	/** 符文石物品（{@code BlockItem} + {@code BLOCK_STATE.RUNE=rune}，放置即该符文）。 */
	private static BlockItem runestoneItem(Block block, ResourceKey<Item> key, int rune) {
		return new BlockItem(block, new Item.Properties().setId(key).component(
				net.minecraft.core.component.DataComponents.BLOCK_STATE,
				net.minecraft.world.item.component.BlockItemStateProperties.EMPTY
						.with(MiteRunestoneBlock.RUNE, rune)));
	}

	private static Block registerOnionBlock(String name, boolean dead) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		Block block = dead
				? new MiteDeadCropBlock(BlockBehaviour.Properties.of().setId(blockKey)
						.mapColor(MapColor.PLANT).noCollision().randomTicks().strength(0.0F).noLootTable())
				: new MiteOnionBlock(BlockBehaviour.Properties.of().setId(blockKey)
						.mapColor(MapColor.PLANT).noCollision().randomTicks().strength(0.0F));
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		return block;
	}

	private static void registerItem(String name) {
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
		Item item = new Item(new Item.Properties().setId(itemKey));
		Registry.register(BuiltInRegistries.ITEM, itemKey, item);
		INGOTS.put(name, item);
	}

	/**
	 * canonical {@code aqz.mantleOrCore:291-298} + {@code BlockMantleOrCore}：
	 * 不可破坏（hardness -1）/抗爆 6000000（{@code .b(6000000.0F)}）/发光 0.9→亮度 13（{@code .a(0.9F)} 实际 setter {@code aqz.a(float):707-709} = {@code (int)(15.0F*0.9F)}）/
	 * 不可搬运（{@code canBeCarried()=false} → 无掉落、无物品）。
	 * `core`（metadata 1，canonical 为同一方块另一状态）本段仍以独立方块近似，标记未完成。
	 */
	private static Block registerMantle(String name) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		Block block = new MiteMantleBlock(BlockBehaviour.Properties.of()
				.setId(blockKey)
				.mapColor(MapColor.COLOR_BLACK)
				.strength(-1.0F, 6000000.0F)
				.lightLevel(state -> MANTLE_LIGHT)
				.sound(SoundType.STONE)
				.randomTicks()
				.noLootTable());
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		// canonical {@code yc.g[mantleOrCore.cF] = new ItemMantleOrCore(mantleOrCore, names)}（{@code yl} = ItemBlock）：
		// R196 该方块虽 {@code canBeCarried()=false}（无掉落），但**有物品**并挂在创造栏（{@code .a(ww.b)}）；
		// 名称按子类型：core → "tile.core"，其余 → "tile.mantle"。
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey)));
		return block;
	}

	/** 注册一个可用的工作台（MITE 工具台）。 */
	private static void registerCraftingTable(String name, MapColor mapColor, float hardness) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));

		Block block = new CraftingTableBlock(BlockBehaviour.Properties.of()
				.setId(blockKey)
				.mapColor(mapColor)
				.strength(hardness, 3.0F)
				.sound(SoundType.WOOD));

		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey)));
	}

	/** MITE 熔炉方块（接入原版熔炉方块实体）。 */
	public static final java.util.List<Block> FURNACES = new java.util.ArrayList<>();

	/** 注册一个可用的熔炉。 */
	private static void registerFurnace(String name, MapColor mapColor, float hardness) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));

		Block block = new net.minecraft.world.level.block.FurnaceBlock(BlockBehaviour.Properties.of()
				.setId(blockKey)
				.mapColor(mapColor)
				.strength(hardness, 3.5F)
				.lightLevel(state -> state.getValue(net.minecraft.world.level.block.FurnaceBlock.LIT) ? 13 : 0)
				.sound(SoundType.STONE));

		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey)));
		FURNACES.add(block);
	}

	/** 注册一个可作为燃料的方块（R66：木制品可烧）。 */
	private static void registerFuelBlock(String name, MapColor mapColor, float hardness) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));

		Block block = new Block(BlockBehaviour.Properties.of()
				.setId(blockKey)
				.mapColor(mapColor)
				.strength(hardness, 3.0F)
				.sound(SoundType.WOOD));

		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties()
				.setId(itemKey)
				.cookingFuel(net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COOKING_TIME_WOOD_BLOCKS)));
	}

	public static void register() {
		ONIONS = registerOnionBlock("onions", false);
		ONIONS_DEAD = registerOnionBlock("onions_dead", true);
		WHEAT_DEAD = registerOnionBlock("wheat_dead", true);
		CARROTS_DEAD = registerOnionBlock("carrots_dead", true);
		POTATOES_DEAD = registerOnionBlock("potatoes_dead", true);
		for (Object[] metal : METALS) {
			String name = (String) metal[0];
			MapColor color = (MapColor) metal[1];
			float oreHardness = (Float) metal[2];
			float blockHardness = (Float) metal[3];

			if (oreHardness >= 0.0F) {
				registerBlock(name + "_ore", color, oreHardness);
				ORES.put(name + "_ore", BuiltInRegistries.BLOCK.getValue(id(name + "_ore")));
			}
			registerBlock(name + "_block", color, blockHardness);
			registerItem(name + "_ingot");
			registerItem(name + "_nugget");

			METAL_BLOCKS.put(name + "_block", BuiltInRegistries.BLOCK.getValue(id(name + "_block")));
		}

		// MITE 特殊方块
		// R196 aqz.runestoneMithril(247)/runestoneAdamantium(198)：runegate 边框四角（aps.getRunegateType:305-339）。
		// R196 **只有**这两个符文石方块（无通用 runestone；旧端口自造的 `mite:runestone` 已按 C6 移除）。
		RUNESTONE_MITHRIL = registerRunestone("runestone_mithril", false);
		RUNESTONE_ADAMANTIUM = registerRunestone("runestone_adamantium", true);
		MANTLE = registerMantle("mantle");
		// R196 aqz.mantleOrCore 的 metadata 1（core）与 metadata 0（mantle）**同方块同属性**
		// （硬 -1 / 抗爆 6000000 / 亮度 13 / randomTicks / noLootTable）→ 端口两个 id 必须同注册。
		CORE = registerMantle("core");
		WITHERWOOD = Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, id("witherwood")),
				new MiteWitherwoodBlock(BlockBehaviour.Properties.of()
						.setId(ResourceKey.create(Registries.BLOCK, id("witherwood")))
						.mapColor(MapColor.COLOR_BLACK).strength(0.0F).sound(SoundType.GRASS).noCollision().instabreak()));
		Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, id("witherwood")),
				new BlockItem(WITHERWOOD, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("witherwood")))));
		// aoo metadata 2: nether gravel, BlockFalling with the nether_gravel texture.
		ResourceKey<Block> netherGravelKey = ResourceKey.create(Registries.BLOCK, id("nether_gravel"));
		NETHER_GRAVEL = Registry.register(BuiltInRegistries.BLOCK, netherGravelKey,
				new MiteNetherGravelBlock(BlockBehaviour.Properties.of().setId(netherGravelKey)
						.mapColor(MapColor.NETHER).strength(0.6F).sound(SoundType.GRAVEL)));
		ResourceKey<Item> netherGravelItemKey = ResourceKey.create(Registries.ITEM, id("nether_gravel"));
		Registry.register(BuiltInRegistries.ITEM, netherGravelItemKey,
				new BlockItem(NETHER_GRAVEL, new Item.Properties().setId(netherGravelItemKey)));
		ResourceKey<Block> infestedKey = ResourceKey.create(Registries.BLOCK, id("infested_netherrack"));
		INFESTED_NETHERRACK = Registry.register(BuiltInRegistries.BLOCK, infestedKey,
				new MiteInfestedNetherrackBlock(BlockBehaviour.Properties.of().setId(infestedKey)
						.mapColor(MapColor.NETHER).strength(0.8F, 0.75F).requiresCorrectToolForDrops()));

		// R196 aqs metadata=4：Copperspine 宿主（纹理仍取石头，见 aqs.a:14-21）；破坏恒不掉落，故不注册 BlockItem。
		ResourceKey<Block> copperspineKey = ResourceKey.create(Registries.BLOCK, id("infested_copperspine"));
		INFESTED_COPPERSPINE = Registry.register(BuiltInRegistries.BLOCK, copperspineKey,
				new InfestedBlock(net.minecraft.world.level.block.Blocks.STONE, BlockBehaviour.Properties.of().setId(copperspineKey)
						.mapColor(MapColor.STONE).strength(1.5F, 0.75F).requiresCorrectToolForDrops()));

		// MITE 各材质熔炉（可用）
		registerFurnace("furnace_cobblestone", MapColor.STONE, 2.0F);
		registerFurnace("furnace_clay", MapColor.CLAY, 0.5F);
		registerFurnace("furnace_hardened_clay", MapColor.TERRACOTTA_ORANGE, 1.0F);
		registerFurnace("furnace_sandstone", MapColor.SAND, 1.0F);
		registerFurnace("furnace_netherrack", MapColor.NETHER, 8.0F);
		registerFurnace("furnace_obsidian", MapColor.COLOR_BLACK, 4.0F);

		// aqz.L:48/c(float):755: both BlockGoldOre subtypes have hardness 2.4F.
		ResourceKey<Block> goldKey = ResourceKey.create(Registries.BLOCK, id("nether_gold_ore"));
		Block netherGold = Registry.register(BuiltInRegistries.BLOCK, goldKey,
				new MiteNetherGoldOreBlock(BlockBehaviour.Properties.of().setId(goldKey)
						.mapColor(MapColor.NETHER).strength(2.4F, 3.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
		ResourceKey<Item> goldItemKey = ResourceKey.create(Registries.ITEM, id("nether_gold_ore"));
		Registry.register(BuiltInRegistries.ITEM, goldItemKey,
				new BlockItem(netherGold, new Item.Properties().setId(goldItemKey)));

		// R196 aps: runegate is a portal state, not a separate rune_door block (E1/C6).

		ResourceKey<Block> portalKey = ResourceKey.create(Registries.BLOCK, id("mite_portal"));
		PORTAL = Registry.register(BuiltInRegistries.BLOCK, portalKey,
				new MitePortalBlock(BlockBehaviour.Properties.of().setId(portalKey)
						.mapColor(MapColor.COLOR_PURPLE).strength(-1.0F).lightLevel(state -> 11)
						.randomTicks()
						// canonical aps:625-628 canBeCarried() = false ⇒ 活塞不可推动；26.3 缺省已是
						// PushReaction.PUSH_PULL（BlockBehaviour:1022），必须显式 IMMOVEABLE（= 黑曜石级别；
						// 26.3 枚举只有 PUSH_PULL/PUSH/POPPED/IMMOVEABLE/IGNORE_ENTITY，无 BLOCK 常量）。
						.pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)
						.noCollision().noOcclusion().noLootTable()));

		// 蓝莓灌木丛（R92）：R196 BlockBush 小灌木（十字、徒手可采、草/土着地），非整块石质方块。
		ResourceKey<Block> bushKey = ResourceKey.create(Registries.BLOCK, id("blueberry_bush"));
		Block blueberryBush = Registry.register(BuiltInRegistries.BLOCK, bushKey,
				new MiteBlueberryBushBlock(BlockBehaviour.Properties.of().setId(bushKey)
						.mapColor(MapColor.PLANT).strength(0.2F).sound(SoundType.GRASS)
						.noCollision().instabreak().noOcclusion()));
		ResourceKey<Item> bushItemKey = ResourceKey.create(Registries.ITEM, id("blueberry_bush"));
		Registry.register(BuiltInRegistries.ITEM, bushItemKey,
				new BlockItem(blueberryBush, new Item.Properties().setId(bushItemKey)));

		// R196 **无**凋零木木材套（`aqz`/资源包/`MITE_EN.lang` 仅有 `tile.witherwood.name=Witherwood Bush`，
		// 即 `ant` BlockDeadBush 的 metadata 1 子类型「凋零木灌木」，无 log/planks/sapling/leaves）→
		// 端口旧自造的 `witherwood_{log,planks,sapling,leaves}`（占位贴图）已按裁决 C6 物理注销。
		NETHER_LAVA_FLOW = registerR196Lava("nether_lava_flow");
		NETHER_LAVA_STILL = registerR196Lava("nether_lava_still");

		// 砧（MITE 7 种金属铁砧；R196 aqz:145/229-233/254；va 容器）
		java.util.Map<String, Integer> anvilMetals = new java.util.LinkedHashMap<>();
		anvilMetals.put("copper", 4);
		anvilMetals.put("silver", 4);
		anvilMetals.put("gold", 4);
		anvilMetals.put("iron", 8);
		anvilMetals.put("mithril", 64);
		anvilMetals.put("adamantium", 256);
		anvilMetals.put("ancient_metal", 16);
		Set<Block> anvilBlocks = new java.util.HashSet<>();

		for (java.util.Map.Entry<String, Integer> metal : anvilMetals.entrySet()) {
			String name = metal.getKey() + "_anvil";
			ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
			ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
			Block block = new MiteAnvilBlock(metal.getValue(), BlockBehaviour.Properties.of()
					.setId(key).mapColor(MapColor.METAL).strength(1.2F * metal.getValue(), 3.0F)
					.sound(ANVIL_SOUND).noOcclusion()); // R196 amv:143-146: portable with any held item.
			Registry.register(BuiltInRegistries.BLOCK, key, block);
			Registry.register(BuiltInRegistries.ITEM, itemKey, new MiteAnvilItem(block, metal.getKey(),
					metal.getValue(), new Item.Properties().setId(itemKey)));
			anvilBlocks.add(block);

			if (metal.getKey().equals("iron")) {
				ANVIL_BLOCK = block;
			}
		}

		MITE_ANVIL_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("mite_anvil"),
				new BlockEntityType<>(MiteAnvilBlockEntity::new, Set.copyOf(anvilBlocks)));

		// R196 绿宝石附魔台（aqz.enchantmentTableEmerald，id245）：功率 ×2，共用附魔容器。
		ResourceKey<Block> emeraldTableKey = ResourceKey.create(Registries.BLOCK, id("emerald_enchanting_table"));
		EMERALD_ENCHANTING_TABLE = Registry.register(BuiltInRegistries.BLOCK, emeraldTableKey,
				new MiteEmeraldEnchantingTable(BlockBehaviour.Properties.of().setId(emeraldTableKey)
						.mapColor(MapColor.COLOR_GREEN).strength(2.4F, 20.0F).lightLevel(s -> 7).noOcclusion()));
		ResourceKey<Item> emeraldTableItemKey = ResourceKey.create(Registries.ITEM, id("emerald_enchanting_table"));
		Registry.register(BuiltInRegistries.ITEM, emeraldTableItemKey,
				new BlockItem(EMERALD_ENCHANTING_TABLE, new Item.Properties().setId(emeraldTableItemKey)));

		// R196 黑曜石半砖/楼梯（aqz.obsidianSingleSlab 227 / obsidianDoubleSlab 226 / stairsObsidian 228）：
		// 材料 akc.obsidian（方块 aqz.au 硬度 2.4、抗爆 20）。现代 SlabBlock 内部即以 double 状态表达双半砖。
		ResourceKey<Block> obsidianSlabKey = ResourceKey.create(Registries.BLOCK, id("obsidian_slab"));
		Block obsidianSlab = Registry.register(BuiltInRegistries.BLOCK, obsidianSlabKey,
				new net.minecraft.world.level.block.SlabBlock(BlockBehaviour.Properties.of().setId(obsidianSlabKey)
						.mapColor(MapColor.COLOR_BLACK).strength(2.4F, 20.0F).sound(SoundType.STONE)
						.requiresCorrectToolForDrops()));
		ResourceKey<Item> obsidianSlabItemKey = ResourceKey.create(Registries.ITEM, id("obsidian_slab"));
		Registry.register(BuiltInRegistries.ITEM, obsidianSlabItemKey,
				new BlockItem(obsidianSlab, new Item.Properties().setId(obsidianSlabItemKey).useBlockDescriptionPrefix()));
		ResourceKey<Block> obsidianStairsKey = ResourceKey.create(Registries.BLOCK, id("obsidian_stairs"));
		Block obsidianStairs = Registry.register(BuiltInRegistries.BLOCK, obsidianStairsKey,
				new net.minecraft.world.level.block.StairBlock(net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState(),
						BlockBehaviour.Properties.of().setId(obsidianStairsKey).mapColor(MapColor.COLOR_BLACK)
								.strength(2.4F, 20.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
		ResourceKey<Item> obsidianStairsItemKey = ResourceKey.create(Registries.ITEM, id("obsidian_stairs"));
		Registry.register(BuiltInRegistries.ITEM, obsidianStairsItemKey,
				new BlockItem(obsidianStairs, new Item.Properties().setId(obsidianStairsItemKey).useBlockDescriptionPrefix()));

		// R196 砂岩变体（aqh 子类型 0=Regular/1=Chiseled/2=Smooth/3=Sacred）：端口以独立方块承载 subtype 3。
		// canonical aqz.V = new aqh(24).a(k).c(0.8F)（材质 stone、硬度 0.8F、modifyMinHarvestLevel(-1)）；
		// aqh.a(mt):45-54 的贴图数组 b={normal,carved,smooth,smooth} ⇒ Sacred 复用 smooth 贴图。
		registerBlock("sacred_sandstone", MapColor.SAND, 0.8F);

		// F-0083: R196 apy ordinary pumpkin carrier; keep the four-way metadata state separate from vanilla PumpkinBlock lifecycle.
		// canonical apy.java:8-13 super(..., akc.B, ...) → block material B; akc.java:68 B=akc("pumpkin", ake.i) → map_color (7,31744) = MapColor.PLANT。
		// aqz.java:126 bf = new apy(86,false).c(0.6F) → 硬度 0.6F（vanilla pumpkin 为 1.0F，须覆盖）。物品材质仅 B（apy.java:162-167 addItemBlockMaterials ordinary 只有 akc.B）。
		ResourceKey<Block> directionalPumpkinKey = ResourceKey.create(Registries.BLOCK, id("r196_directional_pumpkin"));
		R196_DIRECTIONAL_PUMPKIN = Registry.register(BuiltInRegistries.BLOCK, directionalPumpkinKey,
				new MiteR196DirectionalPumpkinBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.PUMPKIN)
						.setId(directionalPumpkinKey).overrideDescription("block.minecraft.pumpkin").mapColor(MapColor.PLANT).strength(0.6F)));
		ResourceKey<Item> directionalPumpkinItemKey = ResourceKey.create(Registries.ITEM, id("r196_directional_pumpkin"));
		Registry.register(BuiltInRegistries.ITEM, directionalPumpkinItemKey,
				new BlockItem(R196_DIRECTIONAL_PUMPKIN,
						new Item.Properties().setId(directionalPumpkinItemKey).overrideDescription("block.minecraft.pumpkin").stacksTo(8)
								.component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
									net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD).build())));

		// F-0083: R196 apy lit pumpkin is a separate id 91 (not an LIT property on id 86).
		// canonical apy.java:8-13 super(..., akc.B, ...) → block material B（mapColor PLANT 同 ordinary）；aqz.java:131 bk = new apy(91,true).c(1.0F).a(0.8F) → 硬度 1.0F、光 0.8F×15≈12 级。
		// 物品材质 B,d,coal（apy.java:162-167 lit 额外 addMaterial(akc.d, akc.coal)）——host 26.3 无 ItemBlock material runtime API，经 port_to_r196_ids.tsv material 列表达（提案）。
		ResourceKey<Block> litDirectionalPumpkinKey = ResourceKey.create(Registries.BLOCK, id("r196_lit_directional_pumpkin"));
		R196_LIT_DIRECTIONAL_PUMPKIN = Registry.register(BuiltInRegistries.BLOCK, litDirectionalPumpkinKey,
				new MiteR196LitDirectionalPumpkinBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.PUMPKIN)
						.setId(litDirectionalPumpkinKey).overrideDescription("block.minecraft.jack_o_lantern").mapColor(MapColor.PLANT).strength(1.0F).randomTicks().lightLevel(state -> 12)));
		ResourceKey<Item> litDirectionalPumpkinItemKey = ResourceKey.create(Registries.ITEM, id("r196_lit_directional_pumpkin"));
		Registry.register(BuiltInRegistries.ITEM, litDirectionalPumpkinItemKey,
				new BlockItem(R196_LIT_DIRECTIONAL_PUMPKIN,
						new Item.Properties().setId(litDirectionalPumpkinItemKey).overrideDescription("block.minecraft.jack_o_lantern").stacksTo(8)));

		// R196 花为 BlockPlant（十字植物，**非实心**；BlockPlant:8-12 形状 0.3..0.7/0..0.6、maxStackSize 32）。
		for (String flower : new String[]{"rose", "orchid", "allium", "tulip", "dahlia", "daisy", "dandelion"}) {
			Block petals = registerFlowerBlock("flower_" + flower);
			// R196 BlockFlowerPotMulti(248) + aoj.onBlockActivated:51-60：MITE 多花可入花盆（canonical 单方块 metadata 1..12）。
			// 现代等价：每种花一个 potted_<flower>（{@code FlowerPotBlock} 构造器自动登记 POTTED_BY_CONTENT，用于空盆右击放入）。
			// R196 无花盆子类型物品（zh.java:231 花盆只对应 tile.flowerPot）→ 端口不为 potted_* 注册物品。
			ResourceKey<Block> pottedKey = ResourceKey.create(Registries.BLOCK, id("potted_" + flower));
			Block potted = Registry.register(BuiltInRegistries.BLOCK, pottedKey,
					new net.minecraft.world.level.block.FlowerPotBlock(petals,
							BlockBehaviour.Properties.of().setId(pottedKey).strength(0.0F).sound(SoundType.STONE)
									.noOcclusion().instabreak()));
			POTTED.put(flower, potted);
		}
		// R196 花盆 metadata 12 = 枯萎木（aoj.java:180,216-218,221-232）：可入盆，且有专属粒子与凋零接触效果。
		ResourceKey<Block> pottedWitherwoodKey = ResourceKey.create(Registries.BLOCK, id("potted_witherwood"));
		Registry.register(BuiltInRegistries.BLOCK, pottedWitherwoodKey,
				new MitePottedWitherwoodBlock(WITHERWOOD,
						BlockBehaviour.Properties.of().setId(pottedWitherwoodKey).strength(0.0F).sound(SoundType.STONE)
								.noOcclusion().instabreak()));

		// MITE 工具台（R149+，按材质分级；可用作工作台）
		// arv构造→BlockHardness.workbench→planks*2，木材完整硬度1.2F。
		float workbenchHardness = (1.2F * 2.0F / 3.0F) * 2.0F;
		registerCraftingTable("tool_table_flint", MapColor.WOOD, workbenchHardness);
		registerCraftingTable("tool_table_obsidian", MapColor.WOOD, workbenchHardness);
		// arv:18-22,56-78: the obsidian table keeps its four log subtypes.
		for (String wood : new String[]{"spruce", "birch", "jungle"}) {
			registerCraftingTable("tool_table_obsidian_" + wood, MapColor.WOOD, workbenchHardness);
		}
		java.util.List<Block> strongboxes = new java.util.ArrayList<>();
		for (String metal : new String[]{"copper", "silver", "gold", "iron", "mithril", "adamantium", "ancient_metal"}) {
			int durability = METAL_DURABILITY.get(metal);
			registerCraftingTable("tool_table_" + metal, MapColor.WOOD, workbenchHardness);
			// R196 BlockStrongbox: setHardnessRelativeToWood(BlockHardness.log) = 1.2 × durability。
			Block chest = registerStrongbox(metal + "_chest", MapColor.STONE, 1.2F * durability);
			strongboxes.add(chest);
			// R196 「铁门/铁栏杆」使用**原版**（{@code aqz.aQ = anz(71)} / {@code aqz.bu = aqy(101, "iron_bars")}）
			// → 端口不再自造 {@code mite:iron_door}/{@code mite:iron_fence}（见 C6 注销清单）。
			if (metal.equals("iron")) {
				continue;
			}
			// R196 金属门（{@code anz} = BlockDoor，如 {@code doorCopper = new anz(208, akc.copper)}；
			// 构造 {@code setHardnessRelativeToWood(0.5F)} = 0.5 × durability）→ 真实门形状。
			ResourceKey<Block> doorKey = ResourceKey.create(Registries.BLOCK, id(metal + "_door"));
			Block door = Registry.register(BuiltInRegistries.BLOCK, doorKey,
					new net.minecraft.world.level.block.DoorBlock(
							net.minecraft.world.level.block.state.properties.BlockSetType.IRON,
							BlockBehaviour.Properties.of().setId(doorKey).mapColor(MapColor.STONE)
									.strength(0.5F * durability, 3.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()
									.noOcclusion()));
			ResourceKey<Item> doorItemKey = ResourceKey.create(Registries.ITEM, id(metal + "_door"));
			Registry.register(BuiltInRegistries.ITEM, doorItemKey,
					new net.minecraft.world.item.DoubleHighBlockItem(door,
							new Item.Properties().setId(doorItemKey).useBlockDescriptionPrefix()));
			// R196 金属栏杆实为 {@code aqy}（BlockPane，如 {@code fenceCopper = new aqy(213, "copper_bars", …)}）；
			// `.setHardnessRelativeToWood(0.4F)` = 0.4 × durability、`setMaxStackSize(16)`。
			ResourceKey<Block> fenceKey = ResourceKey.create(Registries.BLOCK, id(metal + "_fence"));
			Block fence = Registry.register(BuiltInRegistries.BLOCK, fenceKey,
					new net.minecraft.world.level.block.IronBarsBlock(BlockBehaviour.Properties.of().setId(fenceKey)
							.mapColor(MapColor.STONE).strength(0.4F * durability, 3.0F).sound(SoundType.STONE)
							.requiresCorrectToolForDrops().noOcclusion()));
			ResourceKey<Item> fenceItemKey = ResourceKey.create(Registries.ITEM, id(metal + "_fence"));
			Registry.register(BuiltInRegistries.ITEM, fenceItemKey,
					new BlockItem(fence, new Item.Properties().setId(fenceItemKey).useBlockDescriptionPrefix()));
			// R196 无金属 活板门/半砖/楼梯/第二套栏杆 → 原端口自造者已移除（见 content-removal/PORT-REMOVAL-LIST.md 第五节）。
		}
		MITE_CHEST = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("mite_chest"),
				new BlockEntityType<>(MiteStrongboxBlockEntity::new, Set.copyOf(strongboxes)));
	}
}
