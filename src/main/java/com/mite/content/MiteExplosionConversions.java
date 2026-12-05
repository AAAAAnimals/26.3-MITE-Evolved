package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * R196 爆炸掉落（工单 #18 完整化）：canonical {@code aqz.dropBlockAsEntityItem:1183-1215} 默认 handler。
 *
 * <p>溢出结构（canonical 顺序）：
 * <pre>
 * if (info.wasExploded()) {
 *    this == aq(砖块 id45)  → dropBlockAsEntityItem(yc.aJ(砖块物品), qty=1, chance=1.5F)
 *    this == B(id4 圆石) / at(id48 苔石) → dropBlockAsEntityItem(K = aoo 砂砾)   // qty=1 chance=1.0
 *    this == T(id22 青金石块) → dropBlockAsEntityItem(yc.aY(染料) subtype 4, qty=9, chance=0.5F)
 *    this.cU == akc.n(cloth) → dropBlockAsEntityItem(yc.M = 线)                 // qty=1 chance=1.0
 *    this.cU == akc.d(wood)  → dropBlockAsEntityItem(yc.F = 木棍)               // qty=1 chance=1.0
 *    this.cU == akc.hardened_clay → 0 ; this.cU == akc.netherrack → 0
 *    this.cU == akc.stone    → dropBlockAsEntityItem(B = 圆石)                  // qty=1 chance=1.0
 *    this == cE(煤炭块 id173) → dropBlockAsEntityItem(yc.o(煤), qty=9, chance=0.5F)
 *    其余 → 自掉（现代默认掉落）
 * }
 * </pre>
 * 且 {@code dropBlockAsEntityItem:1278-1300} 的**材质概率档**在爆炸时先行生效：
 * {@code akc.x/y/s → chance ×= 0.4}、{@code akc.k/z/l/E → chance = 0}（端口 {@link MiteExplosionMaterial}
 * 已表达 ZERO/FORTY_PERCENT，故本类只在 {@code Cat.NORMAL} 下动作）。
 *
 * <p><b>随机调用顺序（关键）</b>：canonical 的产出是
 * {@code for (i = 0; i < quantity; i++) if (world.s.nextFloat() < chance) 产出一件} ⇒ **每次转换都消费
 * `quantity` 次世界随机**（木/布/石/圆石等 qty=1；青金石块/煤炭块 qty=9）。端口沿用既有约定
 * （见 {@code StartingPlantDropsMixin} 的 {@code aqz:1302 每单位消费一次 world.s.nextFloat()}）：
 * 以 {@code level.getRandom()} 承载 R196 {@code world.s} 游标，按同序同次数消费。
 *
 * <p><b>不覆盖</b> R196 有**自身逐方块覆写**者（其覆写在端口已有表达或另登记）：
 * 蘑菇方块 {@code aou}/{@code aok}（材质恰为 wood）、砂岩族 {@code aqh}（材质 stone 且 Sacred→{@code J}）；
 * 另 {@code aql}(石砖→圆石) 与 {@code aqj}(告示牌→木棍) 的覆写结果与材质规则一致，无需单列。
 */
public final class MiteExplosionConversions {
	private MiteExplosionConversions() {
	}

	/** canonical 一次 {@code dropBlockAsEntityItem(info, item, subtype, quantity, chance)}。 */
	private record Drop(Item item, int quantity, float chance) {
	}

	/** R196 逐方块特例（默认 handler 内，**优先于**材质规则）。 */
	private static final Map<Block, Drop> SPECIAL = new HashMap<>();
	/** R196 {@code akc.d}（木材）且**无自身覆写**的端口方块。 */
	private static final Set<Block> WOOD = new HashSet<>();
	/** R196 {@code akc.stone}（石材质）且**无自身覆写**的端口方块。 */
	private static final Set<Block> STONE = new HashSet<>();
	/** canonical {@code aou:70-78}：巨型蘑菇方块 → 掉落的小蘑菇物品。 */
	private static final Map<Block, Item> MUSHROOM_DROPS = new HashMap<>();
	/** canonical {@code BlockDoubleSlab:60-113}：双台阶 → {@code model_block}（端口方块 id；递归取掉落）。 */
	private static final Map<Block, String> DOUBLE_SLAB_MODEL = new HashMap<>();
	/** canonical {@code BlockDoubleSlab}（子类型 4 砖块）⇒ {@code model_block = null} ⇒ **0 掉落**。 */
	private static final Set<Block> DOUBLE_SLAB_ZERO = new HashSet<>();
	/** canonical {@code aok:42-66}（炉族）：爆炸时按 {@code getIdleBlockID()} 取 {@code model_block}（路径）并**递归**。 */
	private static final Map<Block, String> FURNACE_MODEL = new HashMap<>();
	/** canonical {@code aok:42-66}：粘土炉/硬化粘土炉（else 分支）/下界岩炉 ⇒ **0 掉落**。 */
	private static final Set<Block> FURNACE_ZERO = new HashSet<>();
	/**
	 * canonical 爆炸判据下的**零掉落**整类覆写：{@code arg:123}（torch）、{@code aoj:117}（flower_pot）、
	 * {@code aqk:89}（skull）——三者都是「{@code wasExploded()} ⇒ {@code return 0}」，且 **不消费随机**。
	 */
	private static final Set<Block> ZERO_DROPS = new HashSet<>();
	/**
	 * canonical {@code aqz:1217-1219} 的兜底自掉：`this == cE`（煤炭块）之外的**默认链**方块 ⇒
	 * {@code dropBlockAsEntityItem(info, this.d_(metadata))}。
	 *
	 * <p>命中集合由 {@code data/mite/reference/r196_block_self_drop.tsv} 的 {@code self_drop=true} 行给出（机械派生自
	 * {@code reference/MITE-R196-verified-src}）：类链**没有**任何掉落覆写（{@code dropBlockAsEntityItem(BlockBreakInfo)} /
	 * {@code dropBlockAsItself} / {@code public ye d_(int)}），且材质未被 {@code aqz:1183-1215} 的爆炸身份级联
	 * （wood→木棍、stone→圆石、cloth→线、netherrack→0、hardened_clay→0）与材质门零集（plants/cactus/vine/cake）拦下。
	 */
	private static final Set<Block> SELF_DROP = new HashSet<>();
	/**
	 * 前置②自检集：48 张带 {@code minecraft:was_exploded} 条件的战利品表覆盖的方块里的 **32 个**。
	 *
	 * <p>这些表在校准链**之前**就决定了掉落（表里自带 {@code !was_exploded} / {@code was_exploded} 两支与各自的
	 * {@code random_chance}），兜底自掉若与之重叠会**吞表**（门表的下半判定、雪表的 0.4 档等）。
	 * 逐表清单见 {@code F-0350-coverage-matrix.md} §1。
	 *
	 * <p>16 张床表不在此表：canonical {@code anb:266-275} 是**类级覆写**（{@code BlockBed} 的
	 * {@code dropBlockAsEntityItem}），由 {@code convert} 开头的床分支直接接管（头半 0 掉落、脚半
	 * 木棍 1.5F + 线 1.5F），既不需要让表、也不会被兜底自掉吞掉。
	 */
	private static final Set<Block> TABLE_DENY = new HashSet<>();
	/**
	 * canonical **类级覆写**（整类替换基类 {@code aqz:1169} 的方法体）：{@code aol:14-16}（glass id20 ⇒
	 * **6 个** {@code yc.shardGlass} @1.0）、{@code aqy:17-23}（id102 thinGlass ⇒ **1 个**碎片；其它
	 * {@code aqy} 类条栏走 {@code super}/0，不在本表登记）。
	 *
	 * <p>因为整个方法体被替换，基类的材质门 {@code aqz:1285-1297}（{@code akc.s ⇒ chance *= 0.4F}）**不参与**
	 * ⇒ 本表必须在材质门**之前**消费，否则玻璃会被 {@code MiteExplosionMaterial} 的 {@code FORTY_PERCENT} 吞掉。
	 */
	private static final Map<Block, Drop> CLASS_OVERRIDE = new HashMap<>();
	/**
	 * canonical {@code aqy:17-23}（{@code BlockPane} 的**类级覆写**）：
	 * {@code if (this == aqz.bv) return dropBlockAsEntityItem(info, yc.shardGlass); else return this.b ? super.dropBlockAsEntityItem(info) : 0;}
	 *
	 * <p>R196 全部 8 个 {@code aqy} 实例中只有 {@code aqz.bv}（id102 thinGlass）的 {@code b == false}；
	 * 7 个金属栏杆 {@code aqz.bu}（id101 iron_bars）、id199 ancient_metal_bars、id213-217
	 * copper/silver/gold/mithril/adamantium_bars（{@code aqz.java:140,214,231-238}）全部 {@code b == true}
	 * ⇒ 走 {@code super} = 基类 {@code dropBlockAsEntityItem(BlockBreakInfo)} 的默认链
	 * {@code aqz:1217-1219}（{@code this == cE} 之外的 {@code dropBlockAsEntityItem(info, this.d_(metadata))}）
	 * ⇒ **自掉 1 件 @1.0**。
	 *
	 * <p>概率不衰减：金属材质（{@code akc.f/copper/silver/gold/mithril/adamantium/ancient_metal}）不在
	 * {@code aqz:1286-1291} 的 {@code akc.x/y/s → chance *= 0.4F} 与 {@code akc.k/z/l/E → chance = 0} 名单内；
	 * 但仍照常消费 {@code aqz:1302} 的每单位一次 {@code nextFloat}。
	 *
	 * <p>为什么兜底自掉不覆盖它：{@code data/mite/reference/r196_block_self_drop.tsv} 的机械判据是「类链**无**
	 * 掉落覆写」，而 {@code aqy} 恰好有类级覆写（该表把 id101/199/213-217 记为 {@code self_drop=false}）
	 * ⇒ 必须在此显式表达，否则退回现代表（无爆炸专属语义，且随机步长少 1 次）。
	 *
	 * <p><b>不变式</b>：{@code aqy} 的 8 个实例里只有 thinGlass（{@code bv}，{@code aqz:141} 传 {@code ,false}）
	 * 走碎片支；其余 7 个 {@code b=true} ⇒ 走 {@code aqz:1217-1219} 自掉 1 件并消费 1 次 {@code nextFloat}。
	 * 将来若新增 {@code b=false} 的细玻璃子类，必须同步扩 {@code PANE_CLASS_SUPER} 的兄弟集合。
	 */
	private static final Set<Block> PANE_CLASS_SUPER = new HashSet<>();

	/**
	 * canonical {@code aqp:352-354}（台阶族的爆炸分支）：{@code wasExploded ? this.b.dropBlockAsEntityItem(info) : super}。
	 * {@code b} 是 {@code model_block}（材质相同的完整方块），即**递归同一条转换链**取模型方块的掉落——
	 * 所以砖台阶落砖块、砂岩台阶落砂岩、下界砖台阶落下界砖、石英台阶落石英块，且仍走材质门与 {@code d_} 替换。
	 *
	 * <p>键 = 端口台阶方块，值 = 端口模型方块路径（不带命名空间，{@code block} 会依次试 {@code minecraft}/{@code mite}）。
	 */
	private static final Map<Block, String> STAIRS_MODEL = new HashMap<>();

	/**
	 * canonical 的「默认链，但掉落物**不是方块自身**」的类级覆写（都是整类覆写，故材质门不参与）：
	 * {@code aon:190}（草方块 ⇒ {@code aqz.A.cF} = 泥土）/ {@code aof:149}（耕地 ⇒ {@code aqz.A}）/
	 * {@code apk:132}（菌丝 ⇒ {@code aqz.A}）/ {@code anl:8-10}（粘土块 ⇒ {@code yc.aK} ×4 @1.0）。
	 */
	private static final Map<Block, Drop> MODEL_DROPS = new HashMap<>();

	/**
	 * canonical {@code aqd:54-56}（红石灯）：熄灭态 ⇒ {@code super}（自身 1 件 @1.0）；点亮态是**独立 id**
	 * （R196 id124，表里 {@code redstone_lamp_on}）⇒ {@code yc.aE} ×4 @0.25。26.3 把它并成同一方块的
	 * {@code LIT} 状态，故两个集合都登记：熄灭集合含原版 {@code redstone_lamp}（状态判定见 {@code convert}）。
	 */
	private static final Set<Block> LAMP_OFF = new HashSet<>();
	private static final Set<Block> LAMP_ON = new HashSet<>();

	/**
	 * canonical {@code BlockRunestone.java:1-124}（符文块，R196 id 247 mithril / 198 adamantium）：
	 * **类内无** {@code dropBlockAsEntityItem} / {@code dropBlockAsItself} 覆写 ⇒ 落到 {@code aqz:1217-1219}
	 * 默认链 {@code this.dropBlockAsEntityItem(info, this.d_(metadata))} ⇒ 1 件自身 @1.0F、消费 1 次
	 * {@code nextFloat}（{@code aqz:1302-1303}）。
	 *
	 * <p>端口把 R196 的「单物品 16 metadata 子类型」拆成 16 个物品
	 * （{@code MiteBlocks.registerRunestone:246-270}，{@code mite:runestone_mithril[_N]}，N 由
	 * {@code MiteRunestoneBlock.RUNE} 承载）⇒ 掉落必须**按 RUNE 取对应物品**，不能用 {@code block.asItem()}
	 * （那恒为 N=0 的基物品）。
	 */
	private static final Set<Block> RUNE_SELF = new HashSet<>();

	private static boolean initialized;

	/** canonical `art/arj/app/anc/aqp/apw/aow`（木材族）+ 木箱/工作台/书架等。 */
	private static final String[] WOOD_IDS = {
			"oak_log", "oak_planks", "oak_slab", "oak_stairs",
			"spruce_log", "spruce_planks", "spruce_slab", "spruce_stairs",
			"birch_log", "birch_planks", "birch_slab", "birch_stairs",
			"jungle_log", "jungle_planks", "jungle_slab", "jungle_stairs",
			"bookshelf", "chest", "trapped_chest", "crafting_table", "daylight_detector",
			"jukebox", "note_block",
			"oak_door", "oak_fence", "oak_fence_gate", "oak_pressure_plate",
			"oak_sign", "oak_wall_sign", "oak_trapdoor",
	};

	/** canonical `akc.stone` 的端口方块（**排除** `aqh` 砂岩族：其自身覆写 Sacred→J）。 */
	private static final String[] STONE_IDS = {
			"stone", "cobblestone", "mossy_cobblestone", "bedrock", "bricks", "brick_slab",
			"stone_bricks", "chiseled_stone_bricks", "cracked_stone_bricks", "mossy_stone_bricks",
			"stone_brick_slab", "stone_brick_stairs", "stone_slab", "stone_pressure_plate",
			"cobblestone_slab", "cobblestone_stairs", "cobblestone_wall", "mossy_cobblestone_wall",
			"smooth_stone_slab", "nether_brick_slab", "quartz_slab",
			"coal_ore", "iron_ore", "gold_ore", "diamond_ore", "emerald_ore", "lapis_ore",
			"redstone_ore", "copper_ore", "nether_quartz_ore",
			"furnace", "dispenser", "dropper", "ender_chest", "enchanting_table",
			"end_stone", "end_portal_frame",
	};

	private static Block block(String path) {
		for (String namespace : new String[]{"minecraft", "mite"}) {
			Block found = BuiltInRegistries.BLOCK.get(Identifier.fromNamespaceAndPath(namespace, path))
					.map(ref -> ref.value()).orElse(null);

			if (found != null) {
				return found;
			}
		}

		return null;
	}

	private static void addAll(Set<Block> target, String... paths) {
		for (String path : paths) {
			Block found = block(path);

			if (found != null) {
				target.add(found);
			}
		}
	}

	private static Item item(String path) {
		for (String namespace : new String[]{"minecraft", "mite"}) {
			Item found = BuiltInRegistries.ITEM.get(Identifier.fromNamespaceAndPath(namespace, path))
					.map(ref -> ref.value()).orElse(null);

			if (found != null) {
				return found;
			}
		}

		return null;
	}

	private static void special(String blockPath, String itemPath, int quantity, float chance) {
		Block found = block(blockPath);
		Item dropped = item(itemPath);

		if (found != null && dropped != null) {
			SPECIAL.putIfAbsent(found, new Drop(dropped, quantity, chance));
		}
	}

	/**
	 * canonical 类级覆写：{@code dropBlockAsEntityItem(info, <item>, 0, quantity, 1.0F)}。
	 *
	 * <p>过的是 {@code aqz:1222-1244} 的 {@code (info, int id_dropped)} 重载 ⇒ {@code quantity} 件、
	 * {@code chance = 1.0F}（**没有**材质门的 0.4 档，也**没有** {@code d_} 替换）。
	 */
	private static void classOverride(String blockPath, String itemPath, int quantity) {
		Block found = block(blockPath);
		Item dropped = item(itemPath);

		if (found != null && dropped != null) {
			CLASS_OVERRIDE.put(found, new Drop(dropped, quantity, 1.0F));
		}
	}

	/** canonical {@code aou:70-78}：巨型蘑菇方块 → 小蘑菇（{@code aqz.ak.cF + this.b} = id39 棕 / id40 红）。 */
	private static void mushroomBlock(String blockPath, String itemPath) {
		Block found = block(blockPath);
		Item dropped = item(itemPath);

		if (found != null && dropped != null) {
			MUSHROOM_DROPS.put(found, dropped);
		}
	}

	/** {@code BlockDoubleSlab:60-113}：爆炸时按**材质/子类型**取 {@code model_block} 并**递归**其掉落。 */
	private static void doubleSlabModel(String slabPath, String modelBlockPath) {
		Block slab = block(slabPath);

		if (slab != null) {
			DOUBLE_SLAB_MODEL.put(slab, modelBlockPath);
		}
	}

	/** 全限定 id（如 {@code minecraft:furnace}）→ 方块；不存在返回 null。 */
	private static Block blockId(String id) {
		return BuiltInRegistries.BLOCK.get(Identifier.parse(id)).map(ref -> ref.value()).orElse(null);
	}

	/** canonical {@code aok:44-63}：炉族爆炸 → {@code model_block}（按其 {@code getIdleBlockID()}）并递归。 */
	private static void furnaceModel(String furnaceId, String modelBlockPath) {
		Block furnace = blockId(furnaceId);

		if (furnace != null) {
			FURNACE_MODEL.put(furnace, modelBlockPath);
		}
	}

	/** canonical {@code aok:46/60-62}：粘土炉直接 0；硬化粘土炉落 else ⇒ 0；下界岩炉 → {@code aqz.bg}（其覆写 ⇒ 0）。 */
	private static void furnaceZero(String furnaceId) {
		Block furnace = blockId(furnaceId);

		if (furnace != null) {
			FURNACE_ZERO.add(furnace);
		}
	}

	/** canonical {@code arg:123} / {@code aoj:117} / {@code aqk:89}：爆炸 ⇒ 直接 {@code return 0}（不抽随机）。 */
	private static void zeroDrop(String blockId) {
		Block block = blockId(blockId);

		if (block != null) {
			ZERO_DROPS.add(block);
		}
	}

	/** 前置②：登记一张带 {@code minecraft:was_exploded} 条件的战利品表覆盖的方块（表先于校准链判定）。 */
	private static void denyTable(String id) {
		Block block = blockId(id);

		if (block != null) {
			TABLE_DENY.add(block);
		}
	}

	/** canonical {@code aqp:352-354}：登记「爆炸 ⇒ 递归模型方块掉落」的台阶。 */
	private static void stairsModel(String stairsPath, String modelBlockPath) {
		Block stairs = block(stairsPath);

		if (stairs != null) {
			STAIRS_MODEL.put(stairs, modelBlockPath);
		}
	}

	/** canonical {@code aon:190} / {@code aof:149} / {@code apk:132} / {@code anl:8-10}：默认链但掉落物固定。 */
	private static void modelDrops(String blockPath, String itemPath, int quantity, float chance) {
		Block found = block(blockPath);
		Item dropped = item(itemPath);

		if (found != null && dropped != null) {
			MODEL_DROPS.put(found, new Drop(dropped, quantity, chance));
		}
	}

	/**
	 * canonical {@code BlockRunestone}/{@code aqz:1219}：默认链自掉 1 件，metadata（= 端口 {@code RUNE}）决定物品。
	 *
	 * <p>端口注册名 = {@code mite:<块路径>[_<rune>]}（{@code MiteBlocks.registerRunestone:253-260}，N=0..15），
	 * 因此令牌 id 由「方块注册路径 + rune」拼出；取不到 ⇒ {@code null}（调用方按 0 件处理，不伪造物品）。
	 */
	private static Item runestoneItem(BlockState state) {
		Block block = state.getBlock();
		Identifier key = BuiltInRegistries.BLOCK.getKey(block);
		int rune = state.hasProperty(MiteRunestoneBlock.RUNE) ? state.getValue(MiteRunestoneBlock.RUNE) : 0;
		String path = rune == 0 ? key.getPath() : key.getPath() + "_" + rune;

		return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(key.getNamespace(), path));
	}

	/**
	 * 读取 {@code data/mite/reference/r196_block_self_drop.tsv} 的 {@code self_drop=true} 行（第 4 列为 flag，
	 * 第 5 列是逗号分隔的端口方块 id）。缺表或缺行 ⇒ 集合空 ⇒ 兜底自掉不生效（保守，绝不误加掉落）。
	 */
	private static void loadSelfDrop() {
		java.io.InputStream stream = MiteExplosionConversions.class
				.getResourceAsStream("/data/mite/reference/r196_block_self_drop.tsv");

		if (stream == null) {
			return;
		}

		try (java.io.BufferedReader reader = new java.io.BufferedReader(
				new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8))) {
			String line;

			while ((line = reader.readLine()) != null) {
				if (line.isEmpty() || line.charAt(0) == '#') {
					continue;
				}

				String[] cells = line.split("\t", -1);

				if (cells.length < 5 || !Boolean.parseBoolean(cells[3].trim())) {
					continue;
				}

				for (String port : cells[4].split(",")) {
					Block block = blockId(port.trim());

					if (block != null) {
						SELF_DROP.add(block);
					}
				}
			}
		} catch (Exception ignored) {
			// 读表失败 ⇒ 集合空 ⇒ 不启用兜底（与缺表同义）。
		}
	}

	private static synchronized void init() {
		if (initialized) {
			return;
		}

		initialized = true;
		// 类级覆写（先于材质门消费）：aol:14-16 glass(id20) ⇒ 6 个玻璃碎片 @1.0（不是 1 件、不是 0.4）；
		// aqy:17-23 id102 thinGlass ⇒ 1 个玻璃碎片（该类的其它条栏 this.b==true 走 super/0，本表不登记）。
		classOverride("glass", "glass_shard", 6);
		classOverride("glass_pane", "glass_shard", 1);
		// aqy:17-23 的 `this.b ? super : 0` 分支（7 个金属栏杆，b=true ⇒ super ⇒ 自掉 1 件 @1.0）。
		// 端口把 R196 的 *_bars 注册成 *_fence（MiteBlocks.java:612-621 用 IronBarsBlock 表达 aqy），
		// iron_bars 沿用原版；block() 会依次试 minecraft/mite 命名空间。
		addAll(PANE_CLASS_SUPER, "iron_bars");
		addAll(PANE_CLASS_SUPER, "ancient_metal_fence");
		addAll(PANE_CLASS_SUPER, "copper_fence");
		addAll(PANE_CLASS_SUPER, "silver_fence");
		addAll(PANE_CLASS_SUPER, "gold_fence");
		addAll(PANE_CLASS_SUPER, "mithril_fence");
		addAll(PANE_CLASS_SUPER, "adamantium_fence");

		// aqz:1184-1194 逐方块特例（**先于**材质规则）。
		special("bricks", "brick", 1, 1.5F);                     // aq:45 → yc.aJ(砖块物品)
		special("cobblestone", "gravel", 1, 1.0F);               // B:4  → K(aoo 砂砾)
		special("mossy_cobblestone", "gravel", 1, 1.0F);         // at:48 → K(aoo 砂砾)
		special("lapis_block", "lapis_lazuli", 9, 0.5F);         // T:22 → yc.aY subtype 4 ×9 @0.5
		special("coal_block", "coal", 9, 0.5F);                  // cE:173 → yc.o ×9 @0.5（爆炸）
		special("ender_chest", "obsidian", 8, 1.0F);             // aod:96-97, own override before stone fallback.

		// 逐方块覆写（canonical `apq`/`apu`/`apz`/`aqd`/`apy`/`aph`/`aqh`）。同材质规则：逐方块特例**先于**材质集合。
		special("obsidian", "obsidian_shard", 6, 0.5F);          // apq:9  → yc.shardObsidian ×6 @0.5
		special("redstone_block", "redstone", 9, 0.5F);          // apu:20 → yc.aE(红石) ×9 @0.5
		special("quartz_block", "quartz", 6, 0.5F);              // apz:99 → yc.cb(下界石英) ×6 @0.5
		special("chiseled_quartz_block", "quartz", 6, 0.5F);     //        （同 id155 族的錾制变体）
		special("quartz_pillar", "quartz", 6, 0.5F);             //        （同 id155 族的柱变体）
		special("redstone_lamp", "redstone", 4, 0.25F);          // aqd:55 → yc.aE ×4 @0.25（现代单方块含 LIT）
		special("pumpkin", "pumpkin_seeds", 1, 1.0F);            // apy:158 → yc.bi(南瓜种子) ×1 @1.0
		special("carved_pumpkin", "pumpkin_seeds", 1, 1.0F);     //         （同 apy 类覆面变体）
		special("jack_o_lantern", "pumpkin_seeds", 1, 1.0F);     // apy(91,true)=litpumpkin（同一 apy 类，覆写同）
		special("melon", "melon_seeds", 1, 1.0F);                // apg:17 → yc.bj(西瓜种子) ×1 @1.0（爆炸；非爆炸 4 片）
		special("emerald_block", "emerald_shard", 9, 1.0F);      // aph:19 → 仅绿宝石块 → yc.shardEmerald ×9 @1.0
		special("diamond_block", "diamond_shard", 9, 1.0F);      // aph:19 → 仅钻石块   → yc.shardDiamond  ×9 @1.0
		special("sandstone", "sand", 1, 1.0F);                   // aqh:66 → J（沙）；爆炸 ⇒ 一律沙（含 Sacred）
		special("chiseled_sandstone", "sand", 1, 1.0F);
		special("cut_sandstone", "sand", 1, 1.0F);
		special("sacred_sandstone", "sand", 1, 1.0F);           // aqh:66；Sacred = 元数据 3（端口独立方块）

		// aou:70-78：巨型蘑菇方块 → 小蘑菇（quantity 由 nextInt(10) 决定，见 convert）。
		mushroomBlock("brown_mushroom_block", "brown_mushroom");
		mushroomBlock("red_mushroom_block", "red_mushroom");

		// BlockDoubleSlab:60-113：爆炸时 model_block 按材质/子类型；**递归**其掉落（info 仍为 exploded）。
		doubleSlabModel("oak_slab", "oak_log");                  // akc.d(木) → aqz.O(log) → 覆写 ⇒ 木棍
		doubleSlabModel("spruce_slab", "oak_log");
		doubleSlabModel("birch_slab", "oak_log");
		doubleSlabModel("jungle_slab", "oak_log");
		doubleSlabModel("stone_slab", "stone");                  // 子类型 0 → aqz.y(stone) → 石材质 ⇒ 圆石
		doubleSlabModel("sandstone_slab", "sandstone");          // 子类型 1 → aqz.V → aqh ⇒ 沙
		doubleSlabModel("cobblestone_slab", "cobblestone");      // 子类型 3 → aqz.B → 覆写 ⇒ 砂砾
		doubleSlabModel("stone_brick_slab", "stone_bricks");     // 子类型 5 → aqz.br → aql:51 ⇒ 圆石
		// SF-0025（2026-10-25 修）：canonical `BlockDoubleSlab.java:78-79` 子类型 **6** → `aqz.bg`
		// = `apm`（id 87 `hellrock`/netherrack，材质 `akc.netherrack`），非 stone；随后按 apm:8-10
		// 的「爆炸 ⇒ 0 掉落」递归。原先本表漏这一支，nether_brick_slab 落进 STONE 集合被当石头
		// ⇒ 抽一次 nextFloat 掉一件圆石（掉率与 RNG 步长双错）。
		doubleSlabModel("nether_brick_slab", "netherrack");
		doubleSlabModel("quartz_slab", "quartz_block");          // 子类型 7 → aqz.cw → apz ⇒ 石英×6@0.5
		Block brickSlab = block("brick_slab");                   // 子类型 4 → model_block = null ⇒ 0 掉落

		if (brickSlab != null) {
			DOUBLE_SLAB_ZERO.add(brickSlab);
		}

		// aok:42-66 炉族：爆炸时按 `getIdleBlockID()` 取 model_block 并**递归**其掉落；
		// 粘土炉 → 0（:46）；硬化粘土炉落 else ⇒ 0；下界岩炉 → aqz.bg（apm 覆写 ⇒ 0）；其余非上述者 ⇒ 0。
		furnaceModel("minecraft:furnace", "cobblestone");            // aqz.aG(id61) → aqz.B ⇒ 砂砾
		furnaceModel("mite:furnace_cobblestone", "cobblestone");
		furnaceModel("mite:furnace_sandstone", "sandstone");         // aqz.V ⇒ aqh ⇒ 沙
		furnaceModel("mite:furnace_obsidian", "obsidian");           // aqz.au ⇒ 黑曜石碎片×6@0.5
		furnaceZero("mite:furnace_clay");
		furnaceZero("mite:furnace_hardened_clay");
		furnaceZero("mite:furnace_netherrack");

		// aoo:11-14（砂砾 id13）：metadata != 1 且**非**玩家采集时（含爆炸）⇒ super = 默认链 ⇒ 自身 1 件
		// （现代原版砾石战利品表有 10% 火石，R196 爆炸恒掉砂砾本身）。
		special("gravel", "gravel", 1, 1.0F);

		// 零掉落族：arg:123 torch ⇒ 0；aoj:117 flower_pot ⇒ 0；aqk:89 skull ⇒ 0（皆不抽随机）。
		zeroDrop("torch");
		zeroDrop("wall_torch");
		zeroDrop("soul_torch");
		zeroDrop("soul_wall_torch");
		zeroDrop("flower_pot");
		zeroDrop("skeleton_skull");
		zeroDrop("skeleton_wall_skull");
		zeroDrop("wither_skeleton_skull");
		zeroDrop("wither_skeleton_wall_skull");
		zeroDrop("zombie_head");
		zeroDrop("zombie_wall_head");
		zeroDrop("creeper_head");
		zeroDrop("creeper_wall_head");
		zeroDrop("dragon_head");
		zeroDrop("dragon_wall_head");
		zeroDrop("player_head");
		zeroDrop("player_wall_head");
		zeroDrop("piglin_head");
		zeroDrop("piglin_wall_head");

		// 前置②：48 张带 `minecraft:was_exploded` 条件的战利品表（`grep -l was_exploded data/<namespace>/loot_table/blocks/`）。
		// 表在 getDrops 之前就落地，兜底自掉必须让开；逐表锚点见 F-0350-coverage-matrix.md §1。
		// 16 张床不在本清单：canonical anb:266-275 是类级覆写，由 convert 的床分支接管（见 `block instanceof BedBlock`）。
		denyTable("minecraft:birch_sapling");
		denyTable("minecraft:cactus");
		denyTable("minecraft:cocoa");
		denyTable("minecraft:hay_block");
		denyTable("minecraft:jungle_sapling");
		denyTable("minecraft:melon");
		denyTable("minecraft:oak_door");
		denyTable("minecraft:oak_sapling");
		denyTable("minecraft:snow_block");
		denyTable("minecraft:spruce_sapling");
		denyTable("minecraft:sugar_cane");
		denyTable("mite:blueberry_bush");
		denyTable("mite:flower_allium");
		denyTable("mite:flower_dahlia");
		denyTable("mite:flower_daisy");
		denyTable("mite:flower_dandelion");
		denyTable("mite:flower_orchid");
		denyTable("mite:flower_rose");
		denyTable("mite:flower_tulip");
		denyTable("mite:furnace_clay");
		denyTable("mite:furnace_cobblestone");
		denyTable("mite:furnace_hardened_clay");
		denyTable("mite:furnace_netherrack");
		denyTable("mite:furnace_obsidian");
		denyTable("mite:furnace_sandstone");
		denyTable("mite:obsidian_slab");
		denyTable("mite:obsidian_stairs");
		denyTable("mite:r196_directional_pumpkin");
		denyTable("mite:r196_lit_directional_pumpkin");

		// 前置①③④：类链无掉落覆写 + 未被 convert 表命中 + 材质 NORMAL ⇒ 表里 self_drop=true 的端口方块。
		loadSelfDrop();

		// ==== aqz:1219 兜底残差补齐（逐行证明见 W02/F-0350-selfdrop-residue.md） ====
		// 表 {@code self_drop=true} 的机械判据是「**类链无**掉落覆写」，所以「类里有覆写、但覆写体本身回到默认链
		// {@code super.dropBlockAsEntityItem(info)}」的方块被表记成 false ⇒ 必须在此显式登记，否则退回现代表
		// （现代爆炸专属表 ⇒ 0 次随机取样；个别物品还会因 {@code was_exploded} 条件直接不掉）。
		// 下面这些端口方块的 R196 行 {@code can_be_carried=true}，所以走 {@code SELF_DROP}（1 件自身 @1.0 + 1 次抽取）。
		addAll(SELF_DROP,
				"tnt",                                    // are:81-87 ⇒ 点燃后 super ⇒ 默认链
				"dragon_egg",                             // aob:113-115 ⇒ super.dropBlockAsItself(info)
				// 铁砧族（amv:222-226）故意不在本集合：掉落物要带累积损伤 ⇒ 走上面的 MiteAnvilBlock 状态分支。
				// 例外：26.3 原版三件铁砧没有 R196 对应 id、也没有累积损伤状态，保持「自身 1 件 + 1 抽」即可。
				"anvil", "chipped_anvil", "damaged_anvil",
				"iron_block", "gold_block", "copper_block", "silver_block", "mithril_block",
				"adamantium_block", "ancient_metal_block"); // aph:18-30 ⇒ 非钻/绿宝石块 ⇒ super

		// R196 行 {@code can_be_carried=false} 的同源方块（不能走 SELF_DROP 的携带性门槛）⇒ 显式整类覆写：
		// 掉落物与件数、次数照 canonical 的 {@code dropBlockAsEntityItem(info, <item>)} 重载（1 件 @1.0）。
		special("brewing_stand", "brewing_stand", 1, 1.0F);   // and:122-124 ⇒ yc.bA
		special("cauldron", "cauldron", 1, 1.0F);             // anj:209-211 ⇒ yc.bB
		special("repeater", "repeater", 1, 1.0F);             // aqf:126-128 ⇒ yc.bd
		special("repeater_off", "repeater", 1, 1.0F);
		special("repeater_on", "repeater", 1, 1.0F);
		special("comparator", "comparator", 1, 1.0F);         // anp:211-213 ⇒ yc.bZ
		special("comparator_off", "comparator", 1, 1.0F);
		special("comparator_on", "comparator", 1, 1.0F);
		special("redstone_wire", "redstone", 1, 1.0F);        // aqb:239-241 ⇒ yc.aE
		special("redstone_dust", "redstone", 1, 1.0F);
		special("tripwire", "string", 1, 1.0F);               // arl:194-196 ⇒ yc.M

		// aqp:352-354：台阶爆炸 ⇒ model_block 的掉落（递归同一转换链，材质门照常参与）。
		stairsModel("brick_stairs", "bricks");
		stairsModel("sandstone_stairs", "sandstone");
		stairsModel("nether_brick_stairs", "nether_bricks");
		stairsModel("quartz_stairs", "quartz_block");

		// aon:190（草方块）/ aof:149（耕地）/ apk:132（菌丝）爆炸（永非玩家采集）⇒ 泥土 1 件 @1.0（1 次抽取）；
		// anl:8-10（粘土块）⇒ 4 个粘土球 @1.0（4 次抽取）。
		modelDrops("grass_block", "dirt", 1, 1.0F);
		modelDrops("grass", "dirt", 1, 1.0F);
		modelDrops("farmland", "dirt", 1, 1.0F);
		modelDrops("mycelium", "dirt", 1, 1.0F);
		modelDrops("mycel", "dirt", 1, 1.0F);                              // apk:131-133 的旧别名（R196 菌丝）
		modelDrops("clay", "clay_ball", 4, 1.0F);                           // anl:8-10（粘土块 ⇒ 4 个粘土球 @1.0）

		// 同源的「爆炸 ⇒ 0、不抽随机」：arp:18-27（蜘蛛网只有被剪刀/剑采集才掉线）、aqz:1204（下界砖材质
		// netherrack ⇒ 身份级联清零）。
		zeroDrop("minecraft:cobweb");
		zeroDrop("minecraft:nether_bricks");

		// aqd:54-56（点亮的红石灯与熄灭态同一覆写：爆炸 ⇒ 4 个红石 @0.25）。
		addAll(LAMP_OFF, "redstone_lamp", "redstone_lamp_off", "redstone_light");
		addAll(LAMP_ON, "redstone_lamp_on");

		// aok:44-63 用 {@code getIdleBlockID()} 取 model_block ⇒ 燃烧态炉子与熄灭态同处理（端口注册成独立方块）。
		furnaceZero("mite:furnace_clay_burning");
		furnaceZero("mite:furnace_hardened_clay_burning");
		furnaceZero("mite:furnace_netherrack_burning");
		furnaceModel("mite:furnace_obsidian_burning", "obsidian");
		furnaceModel("mite:furnace_sandstone_burning", "sandstone");

		addAll(WOOD, WOOD_IDS);
		addAll(STONE, STONE_IDS);
		// 无覆写的 stone 材质方块（canonical aqz:1204 身份级联 ⇒ 圆石）：下界砖栅栏 aoh、绿宝石附魔台 aoc。
		addAll(STONE, "nether_brick_fence", "enchantment_table_emerald", "emerald_enchanting_table");

		// ---- F-0350 残差（9 类里能被端口 id 唯一确定者）：
		// ① BlockSpark（R196 id246，材质 {@code akc.F}=cloth；类体只有 51 行、无掉落覆写，但父类
		//    {@code aoi:358-366} 的 {@code canBeCarried()=false} + {@code dropBlockAsEntityItem ⇒ 0}
		//    是**继承来的整类覆写** ⇒ 爆炸 ⇒ 0 掉落、0 抽随机）⇒ 端口 {@code mite:spark}（W02SparkBlock:28）。
		// ② BlockMantleOrCore（id95）：类内无掉落覆写，但 {@code canBeCarried()=false}（BlockMantleOrCore:16-18）
		//    ⇒ {@code aqz:1217-1219} 的默认链不可携带 ⇒ 0 掉落、0 抽随机；端口拆成 {@code mite:mantle}/{@code mite:core}。
		// ③ BlockFlowerPotMulti（id248）：{@code BlockFlowerPotMulti:82-89} 明确
		//    {@code if (!wasExploded() && !wasCrushed()) {…} else return 0} ⇒ 爆炸 ⇒ 0 件、0 抽随机。
		// ④ BlockStrongbox（R196 金属箱）：{@code BlockStrongbox:85-88}
		//    {@code player != null && !creative && tile_entity.isOwner(player) ? super : 0}；爆炸的
		//    {@code BlockBreakInfo.setExploded:128-132} **只写 reason+explosion，不写 responsible_entity**
		//    ⇒ {@code getResponsiblePlayer()==null}（BlockBreakInfo:281-283）⇒ 0 件、0 抽随机。
		//    端口 id = {@code minecraft.<metal>_chest}（MiteBlocks:588-593）。
		zeroDrop("mite:spark");
		zeroDrop("minecraft:spark");
		zeroDrop("mite:mantle");
		zeroDrop("mite:core");
		zeroDrop("mite:flower_pot_multi");

		for (String metal : new String[]{"copper", "silver", "gold", "iron", "mithril", "adamantium", "ancient_metal"}) {
			zeroDrop("mite:" + metal + "_chest");
		}

		// ⑤ BlockRunestone（id247/198）：无掉落覆写 ⇒ 默认链自掉，符文图案随 metadata 走（见 RUNE_SELF 注释）。
		addAll(RUNE_SELF, "runestone_mithril", "runestone_adamantium");
	}

	/**
	 * canonical {@code aqz:1302-1341}：{@code for (i<quantity) { if (world.s.nextFloat() < chance) { 产出一件;
	 * if (chance > 1.0F && world.s.nextFloat() < chance - 1.0F) 再产出一件; } }}。
	 *
	 * <p>{@code chance > 1} 时第一支恒真（{@code nextFloat() < 1.5F}），随后**追加一次**
	 * {@code nextFloat() < chance-1} 判定 ⇒ 例如木棍 {@code chance=1.5F} = 1 根必得 + 50% 第 2 根，
	 * 概率分支自身消耗 2 次 {@code nextFloat}。完整原版还在两次概率骰之间调用
	 * {@code BlockBreakInfo.createEntityItem:347-352} 消耗三个位置 float；生产调用通过 onDrop
	 * 在该点构造并入队真实实体，随后才进入第二概率骰（见 R196ExplosionConversionMixin）。
	 *
	 * <p>并入 canonical {@code 1305-1319}（产物为**不可携带**方块 ⇒ 换 {@code d_(subtype)}；替代品缺失或
	 * 仍不可携带 ⇒ {@code return num_drops} 早退）与 {@code 1327-1329}（{@code quantity==1 && chance<=1.0F}
	 * 时把容器自定义名复制到掉落物）。
	 *
	 * @return {@code false} = canonical {@code 1310/1315} 的早退（余下 quantity 不再抽随机，且不发经验）。
	 */
	private static boolean roll(List<ItemStack> out, RandomSource random,
			java.util.function.Consumer<ItemStack> onDrop, Drop drop, Component customName) {
		for (int i = 0; i < drop.quantity(); i++) {
			if (random.nextFloat() < drop.chance()) {
				ItemStack stack = carryableSubstitute(new ItemStack(drop.item()));

				if (stack == null) {
					return false;
				}

				if (drop.quantity() == 1 && drop.chance() <= 1.0F && customName != null) {
					stack.set(DataComponents.CUSTOM_NAME, customName);
				}

				onDrop.accept(stack);
				out.add(stack);

				if (drop.chance() > 1.0F && random.nextFloat() < drop.chance() - 1.0F) {
					ItemStack bonus = carryableSubstitute(new ItemStack(drop.item()));

					if (bonus == null) {
						return false;
					}

					onDrop.accept(bonus);
					out.add(bonus);
				}
			}
		}

		return true;
	}

	/**
	 * canonical {@code aqz:1624}：{@code canBeCarried()} 默认 true，逐类覆写为 false —— 端口方块映射：
	 * {@code anb:262}=bed、{@code and:117}=brewing_stand、{@code anh:108}=cake、{@code anj:204}=cauldron、
	 * {@code anm:143}=cocoa、{@code ano:85}=command_block、{@code anp:206}=comparator、{@code anr:319}=crops(wheat)、
	 * {@code anz:411}=door*、{@code aof:143}=farmland、{@code aoi:359}=fire、{@code aoj:112}=flower_pot
	 * （另有 {@code aqc:78-80} 仅**点亮**红石矿时为 false，本判定按方块身份不区分 lit）。
	 */
	/**
	 * canonical {@code aqz:1624-1626}：{@code canBeCarried()} 默认 {@code true}，逐类覆写 {@code false}。
	 *
	 * <p>端口不复制 R196 的类层级，直接取**已出货的 canonical 表** {@code data/mite/reference/r196_block_props.tsv}
	 * 的 {@code can_be_carried} 列（经 {@code port_to_r196_ids.tsv} 机械 join 到端口方块 id，见
	 * {@code MiteBlockCarryable.canBeCarried}）：缺省 = {@code true}，只有表内显式 false 的端口方块不可携带。
	 * 旧实现按方块 id 后缀/名册硬编码（门/床/cake…），会漏掉表里那 66 个 false 中的边缘项。
	 */
	private static boolean nonCarryable(Block block) {
		return block != null && !MiteBlockCarryable.canBeCarried(block);
	}

	/**
	 * canonical {@code aqz:1305-1319}：{@code item_stack.isBlock() && !...canBeCarried()} ⇒
	 * {@code substitute = block.d_(subtype)}（现代 = {@code block.asItem()}）；{@code substitute == null} ⇒ 中止；
	 * {@code substitute} 也不可携带 ⇒ 中止。
	 *
	 * @return {@code null} = canonical 的 {@code return num_drops} 早退。
	 */
	private static ItemStack carryableSubstitute(ItemStack stack) {
		if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) {
			return stack;
		}

		Block block = blockItem.getBlock();

		if (!nonCarryable(block)) {
			return stack;
		}

		ItemStack substitute = new ItemStack(block.asItem());

		if (substitute.isEmpty() || !(substitute.getItem() instanceof BlockItem replaced)
				|| nonCarryable(replaced.getBlock())) {
			return null;
		}

		return substitute;
	}
	/**
	 * canonical {@code aou:68-81}：蘑菇方块（id 99/100）**任何破坏方式**都走
	 * {@code quantity = world.s.nextInt(10) - 7}（爆炸再 -1），且 {@code canBeCarried()=false}
	 * ⇒ **没有 silk 自掉**，也不走现代 loot table（其 uniform(-6,2)+limit_count 概率不同）。
	 *
	 * @return {@code null} = 非蘑菇方块，放行现代逻辑。
	 */
	public static List<ItemStack> plainDrops(BlockState state, RandomSource random) {
		return plainDrops(state, random, ignored -> { });
	}

	public static List<ItemStack> plainDrops(BlockState state, RandomSource random,
			java.util.function.Consumer<ItemStack> onDrop) {
		if (state == null || state.isAir() || random == null) {
			return null;
		}

		init();
		Item mushroom = MUSHROOM_DROPS.get(state.getBlock());

		if (mushroom == null) {
			return null;
		}

		List<ItemStack> drops = new ArrayList<>(2);
		int quantity = random.nextInt(10) - 7;

		if (MiteExplosionDropContext.wasExploded()) {
			quantity--;
		}

		roll(drops, random, onDrop, new Drop(mushroom, quantity, 1.0F), null);
		return drops;
	}

	/**
	 * R196 爆炸掉落的材质/逐方块转换。
	 *
	 * @return 转换后的掉落列表（可能为空 = 明确零掉落）；{@code null} = 无转换（保持现代掉落与既有逐块表）。
	 */
	public static List<ItemStack> convert(BlockState state, RandomSource random) {
		return convert(state, random, ignored -> { });
	}

	/** Invoke onDrop at each successful original drop, before the next probability draw. */
	public static List<ItemStack> convert(BlockState state, RandomSource random,
			java.util.function.Consumer<ItemStack> onDrop) {
		return convert(state, random, onDrop, null);
	}

	/** canonical {@code aqz:1327-1329} 的 {@code info.tile_entity.getCustomInvName()} 由 {@code customName} 承载。 */
	public static List<ItemStack> convert(BlockState state, RandomSource random,
			java.util.function.Consumer<ItemStack> onDrop, Component customName) {
		return convert(state, null, null, random, onDrop, customName);
	}

	/**
	 * 同 {@link #convert(BlockState, RandomSource, java.util.function.Consumer, Component)}，额外携带方块坐标。
	 *
	 * <p>需要坐标的只有一类：canonical 的铁砧覆写 {@code amv:222-226} 先
	 * {@code info.setDamage(tile_entity_anvil.damage)} 再 {@code super.dropBlockAsEntityItem(info)}，
	 * 而 26.3 的掉落转换只拿到 {@code BlockState}，方块实体必须按坐标解引用
	 * （{@link MiteAnvilBlock#createDropAt}）。{@code serverLevel}/{@code blockPos} 为 {@code null} 时
	 * 退化为不带累积损伤的自身掉落（与 {@code aqz:1217-1219} 的默认自身掉落一致）。</p>
	 */
	public static List<ItemStack> convert(BlockState state, ServerLevel serverLevel, BlockPos blockPos,
			RandomSource random, java.util.function.Consumer<ItemStack> onDrop, Component customName) {
		if (state == null || state.isAir() || random == null || !MiteExplosionDropContext.wasExploded()) {
			return null;
		}

		init();

		// canonical 整类覆写「{@code wasExploded() ⇒ return 0}」：torch(arg:123) / flower_pot(aoj:117) /
		// skull(aqk:89)。必须在材质分档之前判定，且**不消费随机**（canonical aqz:1284 在 chance<=0 时直接返回）。
		if (ZERO_DROPS.contains(state.getBlock())) {
			return List.of();
		}

		// canonical aol:14-16 / aqy:17-23 是**类级覆写**：整个 {@code dropBlockAsEntityItem(BlockBreakInfo)}
		// 方法体被替换 ⇒ 基类的材质门 aqz:1285-1297 对玻璃**根本不执行**（玻璃不会按 akc.s 打 0.4F 折）。
		// 所以这条分支必须排在材质门**之前**，否则玻璃被 FORTY_PERCENT 吞掉 ⇒ 退回现代表 ⇒ 0 掉落。
		Drop classOverrideDrop = CLASS_OVERRIDE.get(state.getBlock());

		if (classOverrideDrop != null) {
			List<ItemStack> overrideDrops = new ArrayList<>(classOverrideDrop.quantity());

			if (!roll(overrideDrops, random, onDrop, classOverrideDrop, customName)) {
				return overrideDrops;
			}
			return overrideDrops;
		}

		// aqz:1217-1219: coal blocks roll nine individual pieces at 0.5 on explosion.
		if (state.is(Blocks.COAL_BLOCK)) {
			List<ItemStack> coalDrops = new ArrayList<>(9);
			roll(coalDrops, random, onDrop, new Drop(Items.COAL, 9, 0.5F), customName);
			return coalDrops;
		}

		// aqm:30-31 覆写默认掉落为 8 个 snowball @1.0，但调用 aqz 的概率重载；爆炸时
		// aqz:1285-1287 对 crafted_snow 材质逐单位乘 0.4F。因此每块雪以 8 次 world RNG 骰子各自 0.4 掉落。
		if (state.is(Blocks.SNOW_BLOCK)) {
			List<ItemStack> snowDrops = new ArrayList<>(8);
			roll(snowDrops, random, onDrop, new Drop(Items.SNOWBALL, 8, 0.4F), customName);
			return snowDrops;
		}

		// canonical anb:266-275（{@code BlockBed} 的**类级覆写**，与玻璃同理：整个
		// {@code dropBlockAsEntityItem(BlockBreakInfo)} 方法体被替换 ⇒ 基类材质门 aqz:1285-1297 不参与）：
		// f_(info.getMetadata())（= anb:148-150 的 `(par0 & 8) != 0`，即头半）⇒ return 0；
		// 脚半且 wasExploded ⇒ dropBlockAsEntityItem(info, yc.F.cv, 0, 1, 1.5F) | dropBlockAsEntityItem(info, yc.M.cv, 0, 1, 1.5F)
		// （yc:25 = 木棍 id24；yc:35 = 线 id31；两句用 `|` 相连 ⇒ **都会**求值）。
		// 每件走 aqz:1302-1303 的恒真 {@code nextFloat() < 1.5F} + {@code chance > 1.0F} 追加 {@code nextFloat() < 0.5F}
		// ⇒ 每件 2 次、共 4 次 nextFloat，产出「木棍 1 根必得 + 50% 第 2 根」「线 1 根必得 + 50% 第 2 根」。
		// 顺序硬要求：必须在材质门、TABLE_DENY 与兜底自掉之前 —— 床的 canBeCarried() 是 false（anb:261-264），
		// 落到 aqz:1632-1634 的 d_() 路径只会是 null（0 掉落且不抽随机）；而本分支产出的木棍/线都不是方块物品，
		// 所以 aqz:1305-1319 的「不可携带 ⇒ 换 d_(subtype)」替换不会介入，roll() 也不会因 canBeCarried 提前返回。
		// 不误伤证明：26.3 的 {@code StrawBedBlock} 继承 {@code AbstractBedBlock} 而非 {@code BedBlock}
		// （{@code reference/mc-26.3-src/net/minecraft/world/level/block/StrawBedBlock.java:26}），
		// 而 R196 没有稻草床 ⇒ 它不进入本分支、保持现代掉落，符合「R196 无此方块即不改写」。
		if (state.getBlock() instanceof net.minecraft.world.level.block.BedBlock) {
			List<ItemStack> bedDrops = new ArrayList<>(2);

			if (state.getValue(net.minecraft.world.level.block.BedBlock.PART)
					== net.minecraft.world.level.block.state.properties.BedPart.HEAD) {
				return bedDrops;
			}

			roll(bedDrops, random, onDrop, new Drop(Items.STICK, 1, 1.5F), customName);
			roll(bedDrops, random, onDrop, new Drop(Items.STRING, 1, 1.5F), customName);
			return bedDrops;
		}

		// canonical amv:222-226（铁砧族**类级覆写**）：先 {@code info.setDamage(tile_entity_anvil.damage)}
		// 再 {@code super.dropBlockAsEntityItem(info)} ⇒ 默认链 1 件自身 @1.0（aqz:1302-1303 恒 1 次抽取）。
		// 掉落物不是常量栈（item + 累积损伤 + 放置还原用的 BLOCK_STATE/BLOCK_ENTITY_DATA），无法用
		// {@code Drop(item, qty, chance)} 表达，故由 {@link MiteAnvilBlock#createDropAt} 按坐标生成；
		// 无坐标时退化为不带损伤的自身掉落（与 aqz:1217-1219 一致）。
		if (state.getBlock() instanceof MiteAnvilBlock) {
			List<ItemStack> anvilDrops = new ArrayList<>(1);
			boolean success = random.nextFloat() < 1.0F;   // aqz:1302-1303：chance 1.0F ⇒ 恒真、恒 1 次抽取

			if (success) {
				ItemStack stack = serverLevel != null && blockPos != null
						? MiteAnvilBlock.createDropAt(serverLevel, blockPos, state)
						: new ItemStack(state.getBlock().asItem());

				if (!stack.isEmpty()) {
					if (customName != null) {
						stack.set(DataComponents.CUSTOM_NAME, customName);
					}

					onDrop.accept(stack);
					anvilDrops.add(stack);
				}
			}

			return anvilDrops;
		}

		// canonical aqz:1204（{@code this.cU == akc.hardened_clay ⇒ chance = 0.0F}）⇒ 0 掉落、0 次随机。
		// R196 只有一个「硬化粘土」方块（16 色是元数据），端口对应 terracotta 全家；{@code MiteExplosionMaterial}
		// 只按 {@code Blocks.TERRACOTTA} 逐块识别素色，故此处按标签补齐（釉陶是 26.3 独有，不在 TERRACOTTA 标签内）。
		if (state.is(BlockTags.TERRACOTTA)) {
			return List.of();
		}

		// canonical anh:113-115（{@code BlockCake} 的**类级覆写**，故材质门 aqz:1285-1297 不参与）：
		// {@code return info.getMetadata() == 0 ? super.dropBlockAsEntityItem(info, yc.bb) : 0;}
		// —— R196 的 metadata 就是「已吃掉的片数」（{@code anh:83-88}：{@code slices_consumed = metadata + 1}，
		// 满 {@code getMaxSlices()=6}（anh:73-75）时 {@code world.i} 连块删除），与 26.3 的
		// {@code CakeBlock.BITES}(0..6，{@code MAX_BITES=6}，CakeBlock.java:32-33) 语义**同构**（都是「已吃片数」），
		// 所以单调映射就是恒等：bites==0 ⇒ 1 件 {@code Items.CAKE} @1.0（1 次抽取）；bites>=1 ⇒ 0 件、0 抽随机。
		// 注意：不能把蛋糕留在材质门里 —— {@link MiteExplosionMaterial} 把 CAKE 归 ZERO，那样「完好的蛋糕被炸」
		// 会 0 掉落，而 canonical 明确它不是 ZERO 档（anh 的覆写根本不看 wasExploded）。
		if (state.getBlock() instanceof net.minecraft.world.level.block.CakeBlock) {
			List<ItemStack> cakeDrops = new ArrayList<>(1);

			if (state.getValue(net.minecraft.world.level.block.CakeBlock.BITES) != 0) {
				return cakeDrops;
			}

			if (!roll(cakeDrops, random, onDrop, new Drop(Items.CAKE, 1, 1.0F), customName)) {
				return cakeDrops;
			}
			return cakeDrops;
		}

		// canonical aoz:224-242（树叶子类覆写）：玩家放置位（metadata bit4）⇒0；沼泽 {@code nextInt(2)==0}⇒0（1 抽）；
		// 否则 树苗 0.01（1 抽）→ 木棍 0.05（1 抽）→ 果子/香蕉 0.005（1 抽）。端口**已有一套完整实现**
		// （{@code MiteLeafDrops.leavesDrops:156-191} + {@code R196LeafDropsMixin} 挂在 {@code Block.getDrops} 的
		// RETURN 上，覆盖四种原版树叶、藤蔓、枯木），为避免第二套口径，这里**直接委托**同一个函数：
		// 它按 {@code level.getRandom()}（= canonical {@code info.world.s}）在同一顺序消费同样的随机次数。
		// 端口把「玩家放置」映射为 {@code LeavesBlock.PERSISTENT=true}（R196 的 bit4 在端口即「已结算、不再自然衰减」），
		// 与 {@code MiteLeafDrops:159-161} 的既有口径一致；四种叶子 → leaf_kind 由方块身份（{@code aoz.java:12-15}
		// 的 OAK=0/SPRUCE=1/BIRCH=2/JUNGLE=3）唯一确定，不依赖 tsv 的 metadata 列（该列为空）。
		if (MiteLeafDrops.handles(state)) {
			List<ItemStack> leafDrops = List.of();

			if (serverLevel != null && blockPos != null) {
				List<ItemStack> resolved = MiteLeafDrops.overrideDrops(serverLevel, blockPos, state);

				if (resolved != null) {
					leafDrops = resolved;
				}
			}

			List<ItemStack> out = new ArrayList<>(leafDrops.size());

			for (ItemStack stack : leafDrops) {
				ItemStack drop = carryableSubstitute(stack);

				if (drop == null || drop.isEmpty()) {
					continue;
				}

				onDrop.accept(drop);
				out.add(drop);
			}

			return out;
		}

		// ZERO（植物/仙人掌/藤/蛋糕…）与 FORTY_PERCENT（玻璃/雪/萤石…）默认都交给战利品表/现代逻辑
		// （canonical 在 chance=0 时**不消费随机**）。唯一例外：材质为 FORTY_PERCENT 但类链无掉落覆写的
		// **默认链**方块（{@code SELF_DROP}）——canonical {@code aqz:1285-1287} 先把 {@code chance *= 0.4F}
		// 再走 {@code aqz:1219} 自掉。当前这样的方块只有 beacon（{@code ana}，id138，材质 {@code akc.s}）。
		MiteExplosionMaterial.Cat cat = MiteExplosionMaterial.of(state);
		Block gateBlock = state.getBlock();

		if (cat != MiteExplosionMaterial.Cat.NORMAL
				&& !(cat == MiteExplosionMaterial.Cat.FORTY_PERCENT && SELF_DROP.contains(gateBlock)
						&& !TABLE_DENY.contains(gateBlock))) {
			return null;
		}

		Block block = state.getBlock();
		List<ItemStack> drops = new ArrayList<>(1);

		// canonical aqy:17-23（类级覆写）的 `this.b ? super : 0`：7 个金属栏杆 b=true ⇒ super 默认链 ⇒
		// aqz:1217-1219 自掉 1 件 @1.0（金属材质不受 aqz:1286-1291 的 0.4 档/清零影响），仍消费 1 次 nextFloat。
		if (PANE_CLASS_SUPER.contains(block)) {
			Item barItem = block.asItem();

			if (barItem == Items.AIR) {
				return drops;
			}

			if (!roll(drops, random, onDrop, new Drop(barItem, 1, 1.0F), customName)) {
				return drops;
			}
			return drops;
		}

		// canonical BlockRunestone（无类级覆写）⇒ aqz:1217-1219 默认链：自掉 1 件 @1.0（1 次 nextFloat），
		// 物品由 metadata（端口 RUNE，0..15）决定（MiteBlocks.registerRunestone:253-260 的 16 个物品）。
		if (RUNE_SELF.contains(block)) {
			Item runeItem = runestoneItem(state);

			if (runeItem == null || runeItem == Items.AIR) {
				return drops;
			}

			if (!roll(drops, random, onDrop, new Drop(runeItem, 1, 1.0F), customName)) {
				return drops;
			}
			return drops;
		}

		// canonical aqd:54-56：熄灭态 ⇒ {@code super}（自身 1 件 @1.0，1 次抽取）；点亮态 ⇒ {@code yc.aE} ×4 @0.25
		// （4 次抽取）。26.3 把「点亮」并成 {@code RedstoneLampBlock.LIT} 状态，R196 则是独立 id ⇒ 状态并存判定。
		if (LAMP_OFF.contains(block) || LAMP_ON.contains(block)) {
			boolean lit = LAMP_ON.contains(block)
					|| (state.hasProperty(net.minecraft.world.level.block.RedstoneLampBlock.LIT)
							&& state.getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT));

			if (lit) {
				if (!roll(drops, random, onDrop, new Drop(Items.REDSTONE, 4, 0.25F), customName)) {
					return drops;
				}
			} else {
				Item lampItem = block.asItem();

				if (lampItem != Items.AIR
						&& !roll(drops, random, onDrop, new Drop(lampItem, 1, 1.0F), customName)) {
					return drops;
				}
			}
			return drops;
		}

		// 单台阶已在 MiteExplosionMaterial 归 ZERO ⇒ 此处的 SlabBlock 必为 DOUBLE（canonical BlockDoubleSlab:60-113）。
		if (block instanceof net.minecraft.world.level.block.SlabBlock) {
			if (DOUBLE_SLAB_ZERO.contains(block)) {
				return drops; // model_block = null ⇒ 0 掉落、0 次随机（brick_slab 子类型 4）
			}

			String modelPath = DOUBLE_SLAB_MODEL.get(block);

			if (modelPath != null) {
				Block model = block(modelPath);
				// canonical `model_block.dropBlockAsEntityItem(info)`：info 仍为 exploded ⇒ 递归同一转换链。
				if (model != null) {
					return convert(model.defaultBlockState(), random, onDrop, customName);
				}
			}

			// R196 无对应子类型者（现代独有台阶）⇒ **不拦截**，继续走既有材质集合（登记）。
		}

		// canonical aqp:352-354（台阶族的爆炸分支）：{@code this.b.dropBlockAsEntityItem(info)}（{@code b} = 模型方块）。
		// 递归同一转换链 ⇒ 砖台阶落砖块、砂岩台阶落砂岩、下界砖台阶落下界砖、石英台阶落石英块。
		String stairsModelPath = STAIRS_MODEL.get(block);

		if (stairsModelPath != null) {
			Block stairsModel = block(stairsModelPath);

			if (stairsModel != null) {
				return convert(stairsModel.defaultBlockState(), random, onDrop, customName);
			}
		}

		// canonical aok:42-66（炉族）：粘土/硬化粘土/下界岩 ⇒ 0（0 掉落、0 次随机）。
		if (FURNACE_ZERO.contains(block)) {
			return drops;
		}

		// canonical aok:44-63：砂岩炉 → aqz.V、圆石炉 → aqz.B、黑曜石炉 → aqz.au，再**递归**（info 仍 exploded）。
		String furnaceModel = FURNACE_MODEL.get(block);

		if (furnaceModel != null) {
			Block model = block(furnaceModel);

			if (model != null) {
				return convert(model.defaultBlockState(), random, onDrop, customName);
			}
		}

		// canonical aou:70-78（巨型蘑菇方块）：quantity = world.s.nextInt(10) - 7，爆炸时再 --；
		// 且 dropBlockAsEntityItem 仅在 `quantity >= 1` 时进入掷掷循环 ⇒ [−8, 1]，故至多 1 件。
		Item mushroom = MUSHROOM_DROPS.get(block);

		if (mushroom != null) {
			if (!roll(drops, random, onDrop, new Drop(mushroom, random.nextInt(10) - 8, 1.0F), customName)) {
				return drops;
			}
			return drops;
		}

		Drop special = SPECIAL.get(block);

		if (special != null) {
			if (!roll(drops, random, onDrop, special, customName)) {
				return drops;
			}
			return drops;
		}

		// canonical aon:190 / aof:149 / apk:132 / anl:8-10：整类覆写 ⇒ 类级掉落（泥土 / 粘土球），仍 1 次/件抽取。
		Drop modelDrop = MODEL_DROPS.get(block);

		if (modelDrop != null) {
			if (!roll(drops, random, onDrop, modelDrop, customName)) {
				return drops;
			}
			return drops;
		}

		// canonical anz:416-422（门族）：上半 ⇒ 0；下半 ⇒ {@code wasExploded && material == wood ? 木棍 : getDoorItem()}。
		// 木质门由下方 WOOD 分支按木棍处理，这里只接金属门（铁门与 R196 金属门）⇒ 自身门物品 1 件 @1.0。
		if (block instanceof net.minecraft.world.level.block.DoorBlock && !WOOD.contains(block)) {
			if (state.getValue(net.minecraft.world.level.block.DoorBlock.HALF)
					== net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) {
				return drops;
			}

			Item doorItem = block.asItem();

			if (doorItem == Items.AIR) {
				return drops;
			}

			if (!roll(drops, random, onDrop, new Drop(doorItem, 1, 1.0F), customName)) {
				return drops;
			}
			return drops;
		}

		// akc.n(cloth) → 线（R196 cloth = 现代羊毛；不含地毯/床）。
		if (state.is(BlockTags.WOOL)) {
			if (!roll(drops, random, onDrop, new Drop(Items.STRING, 1, 1.0F), customName)) {
				return drops;
			}
			return drops;
		}

		// art inherits aqz:1200/1235 (1.0F); arj logs retain their 1.5F override.
		if (WOOD.contains(block)) {
			if (block instanceof net.minecraft.world.level.block.DoorBlock
					&& state.getValue(net.minecraft.world.level.block.DoorBlock.HALF)
					== net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) return drops; // anz:417.
			String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
			if (path.equals("bookshelf")) {
				if (!roll(drops, random, onDrop, new Drop(Items.STICK, 1, 1.5F), customName)) {
					return drops;
				}
				if (!roll(drops, random, onDrop, new Drop(Items.PAPER, 1, 1.5F), customName)) {
					return drops;
				} // anc:13-16; yc.aM.
				return drops;
			}
			float chance = path.endsWith("_log") ? 1.5F : 1.0F;
			if (!roll(drops, random, onDrop, new Drop(Items.STICK, 1, chance), customName)) {
				return drops;
			}
			return drops;
		}

		// akc.stone → 圆石。

		// canonical apr:50-65（爆炸分支）+ aqc:80-81（红石矿无爆炸特例，恒 3+nextInt(3) 个红石）。
		List<ItemStack> aprOre = aprExplosionDrops(block, random, onDrop);

		if (aprOre != null) {
			return aprOre;
		}
		if (STONE.contains(block)) {
			if (!roll(drops, random, onDrop, new Drop(Items.COBBLESTONE, 1, 1.0F), customName)) {
				return drops;
			}
			return drops;
		}

		// canonical aqz:1217-1219 的兜底：`this == cE`（煤炭块，已由 SPECIAL 处理）之外的默认链方块 ⇒
		// `dropBlockAsEntityItem(info, this.d_(metadata))`，即 1 件自身方块物品 @chance=1.0F。
		//
		// 前置：① 类链无掉落覆写（SELF_DROP 数据）；② 不在 48 张 was_exploded 表里（TABLE_DENY）；
		// ③ 未被上面的 SPECIAL/STONE/WOOD/aprExplosionDrops/ZERO_DROPS/DOUBLE_SLAB 族/FURNACE 族/MUSHROOM_DROPS 命中
		// （既然执行到这里即成立）；④ 材质 NORMAL（`MiteExplosionMaterial` 的 ZERO/FORTY_PERCENT 已在函数入口让开）。
		//
		// 附加 A：chance=1.0F **仍然**走 aqz:1302-1303 的 `world.s.nextFloat() < chance`（消费 1 次 nextFloat，不短路）；
		// FORTY_PERCENT 材质在此前已按 aqz:1285-1287 乘 0.4F（当前只有 beacon 会走到）。
		// aqz:1632-1634 的 d_(metadata)：canBeCarried() 为 false ⇒ null ⇒ aqz:1246-1253 直接 0 掉落、**不消费随机**。
		if (SELF_DROP.contains(block) && !TABLE_DENY.contains(block) && MiteBlockCarryable.canBeCarried(block)) {
			Item self = block.asItem();

			if (self == Items.AIR) {
				return drops;
			}

			float chance = cat == MiteExplosionMaterial.Cat.FORTY_PERCENT ? 0.4F : 1.0F;

			if (!roll(drops, random, onDrop, new Drop(self, 1, chance), customName)) {
				return drops;
			}
			return drops;
		}

		return null;
	}

	/** canonical {@code aqz:1356-1358}：{@code canDropExperienceOrbs() = this != T}（青金石块永不给经验）。 */
	public static boolean canDropExperienceOrbs(Block block) {
		Block lapis = block("lapis_block");
		return lapis == null || block != lapis;
	}

	/**
	 * canonical {@code yc.java:1192 getExperienceReward(subtype)} = 物品自带 {@code xp_reward}
	 * （{@code yc.setXPReward} 表），叠加 {@code xl.java:55}（染料 subtype 4 = 青金石 ⇒ 5）。
	 *
	 * <p>本转换链只可能产出 {@code redstone}（{@code ys:6} = 5）与 {@code lapis_lazuli}（{@code xl:55} = 5）；
	 * 其余产物（碎片/木棍/线/圆石/砂砾/沙/煤/砖/蘑菇/石英碎片/黑曜石碎片/原矿方块自身）的
	 * {@code xp_reward} 为 0（{@code setXPReward} 全集见 {@code yc.java:20-22/137/171/184-188}、{@code xx:103}）。
	 */
	public static int experienceReward(Item item) {
		return item == Items.REDSTONE || item == Items.LAPIS_LAZULI ? 5 : 0;
	}

	/**
	 * canonical {@code aqz:1343-1348}：{@code xp = item.getExperienceReward(subtype) * num_drops}。
	 *
	 * <p>{@code num_drops} = 本次调用真正产出的件数 = {@code drops.size()}（canonical 每次成功掷骰产出一件；
	 * {@code chance>1} 的追加件同样计入）。canonical 在 {@code 1310/1315} 早退时**不发**经验；端口早退路径把已
	 * 产出部分返回，而当前 {@code init()} 表全部产物均可携带 ⇒ 该分支不可达（回执 PROPOSALS 登记）。
	 */
	public static int experienceFor(List<ItemStack> drops, Block block) {
		if (drops == null || drops.isEmpty() || !canDropExperienceOrbs(block)) {
			return 0;
		}

		int xp = 0;

		for (ItemStack stack : drops) {
			xp += experienceReward(stack.getItem());
		}

		return xp;
	}

	/** canonical {@code aqz:1396-1404 j()}：按 {@code oa.a(int)} 分档，位置 {@code (x+0.5, y+0.5, z+0.5)}。 */
	public static void dropExperience(ServerLevel level, BlockPos pos, int xp) {
		if (MiteExperienceOrbDrops.awardLargeIfNeeded(level, Vec3.atCenterOf(pos), Vec3.ZERO, xp)) {
			return;
		}
		int remaining = xp;

		while (remaining > 0) {
			int value = experienceSplit(remaining);
			remaining -= value;
			level.addFreshEntity(new ExperienceOrb(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, value));
		}
	}

	/** canonical {@code oa.java:235-...} {@code a(int)} 的分档表（2477/1237/617/307/149/73/37/17/7/3/1）。 */
	private static int experienceSplit(int xp) {
		if (xp >= 2477) {
			return 2477;
		}

		if (xp >= 1237) {
			return 1237;
		}

		if (xp >= 617) {
			return 617;
		}

		if (xp >= 307) {
			return 307;
		}

		if (xp >= 149) {
			return 149;
		}

		if (xp >= 73) {
			return 73;
		}

		if (xp >= 37) {
			return 37;
		}

		if (xp >= 17) {
			return 17;
		}

		if (xp >= 7) {
			return 7;
		}

		if (xp >= 3) {
			return 3;
		}

		return 1;
	}

	/**
	 * canonical {@code apr:50-65}（爆炸分支）：钻石/绿宝石/下界石英 → 对应碎片；青金石 → {@code 3 + nextInt(3)} 个
	 * 染料（metadata 4 = 现代 {@code LAPIS_LAZULI}）；煤矿 → {@code id_dropped = -1}（aqz:1284 在循环前拒绝，无随机消费）；其余矿石（铁/金/铜/银/秘银/精金/下界金矿）→ 掉原矿方块自身（{@code apr:63-64} 的 {@code id_dropped = this.cF}）。
	 * 红石矿另属 {@code aqc:80-81}：恒 {@code yc.aE}（红石）{@code 3 + nextInt(3)} 个，不区分是否爆炸。
	 *
	 * <p>RNG 次序同 {@code aqz:1302-1341}：先算 quantity（青金石/红石的内层 {@code nextInt(3)}），
	 * 再按 quantity 逐个 {@code nextFloat()}，成功即 onDrop 构造一个真实实体；
	 * {@code chance = 1.0F}（无采集者/无幸运加成）⇒ 每次判定必成功，实体不得合并。
	 *
	 * @return {@code null} = 非 apr 族矿石，放行后续材质集合（石头 → 圆石等）。
	 */
	private static List<ItemStack> aprExplosionDrops(Block block, RandomSource random,
			java.util.function.Consumer<ItemStack> onDrop) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(block);

		if (id == null) {
			return null;
		}

		String path = id.getPath();
		// 26.3 同时存在原版 minecraft:nether_gold_ore（R196 无对应方块）与本模组 mite:nether_gold_ore（承接 R196 金矿族），
		// 故必须按 namespace 守卫：只有 mite 命名空间才走 apr:63-64 的「爆炸自掉一件」。
		if (path.equals("nether_gold_ore")) {
			return id.getNamespace().equals("mite") ? one(random, block.asItem(), onDrop) : null;
		}

		return switch (path) {
			case "coal_ore" -> List.of(); // apr:62 -> aqz:1284, before any random draw.
			case "diamond_ore" -> one(random, item("diamond_shard"), onDrop);
			case "emerald_ore" -> one(random, item("emerald_shard"), onDrop);
			case "nether_quartz_ore" -> one(random, item("quartz_shard"), onDrop);
			case "lapis_ore" -> stackOf(random, Items.LAPIS_LAZULI, 3 + random.nextInt(3), onDrop);
			case "redstone_ore" -> stackOf(random, Items.REDSTONE, 3 + random.nextInt(3), onDrop);
			case "iron_ore", "gold_ore", "copper_ore", "silver_ore", "mithril_ore", "adamantium_ore" ->
					one(random, block.asItem(), onDrop);
			default -> null;
		};
	}

	private static List<ItemStack> one(RandomSource random, Item item,
			java.util.function.Consumer<ItemStack> onDrop) {
		if (item == null || item == Items.AIR) return List.of();
		random.nextFloat();
		ItemStack stack = new ItemStack(item);
		onDrop.accept(stack);
		return List.of(stack);
	}

	private static List<ItemStack> stackOf(RandomSource random, Item item, int quantity,
			java.util.function.Consumer<ItemStack> onDrop) {
		List<ItemStack> out = new ArrayList<>(Math.max(1, quantity));

		for (int i = 0; i < quantity; i++) {
			random.nextFloat();
			ItemStack stack = new ItemStack(item);
			onDrop.accept(stack);
			out.add(stack);
		}

		return out;
	}
}
