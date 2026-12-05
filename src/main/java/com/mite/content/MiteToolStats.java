package com.mite.content;

import java.util.Map;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * R196 工具采掘模型（{@code xj.java}、{@code akc.java}）——**统一判定**：等级阈值、材质效率、工具类型倍率。
 *
 * <p>材质等级：{@code xj.getMaterialHarvestLevel:60-64} = {@code min_harvest_level}（{@code akc.setMetal}
 * 恒置 {@code is_metal=true}，参数仅表示是否受酸腐蚀）→ 铜/银 2、古金属 3、秘银 4、艾德曼 5。
 * 材质效率 {@code xj.getMaterialHarvestEfficiency:66-117}：铜/银 1.75、秘银 2.5、艾德曼 3.0、古金属 2.0。
 * 基础效率 {@code xj.getBaseHarvestEfficiency:42-44} = 4.0；速度 = 4.0 × 材质效率。
 * 工具类型倍率（{@code getBaseHarvestEfficiency} 覆盖）：战锤/战斧/鹤嘴锄 ×0.75，锄头 {@code yb:14-15} ×0.5，
 * 斧 {@code ya:14-15} 对 {@code aqz.V}（sandstone）×0.5。
 * 等级不足或非有效方块时**工具层**回退 {@code yc.getStrVsBlock:628-630} = 0.0；
 * 玩家层再由 {@code uf.getCurrentPlayerStrVsBlock:872-894} 决定徒手回退（见 {@code PlayerToolSpeedMixin}）。
 */
public final class MiteToolStats {
	private MiteToolStats() {
	}

	/**
	 * 材质：等级 / 效率 / 是否金属。
	 * <p>{@code metal} 对应 canonical {@code akc.isMetal()}（{@code Material.setMetal}）：仅金属材质（本工程五种）
	 * 为 true；**不**从 {@code level} 推断、**不**把所有任意 {@code Material} 实例或未来非金属视为金属。
	 */
	public record Material(int level, float efficiency, boolean metal) {
	}

	/** 工具：材质 + 类型。 */
	public record Tool(Material material, String type) {
	}

	private static final Map<String, Material> MATERIALS = Map.ofEntries(
			Map.entry("flint", new Material(1, 1.25F, false)), // akc.flint level2非金属 -> xj:63减1
			Map.entry("wood", new Material(0, 1.0F, false)), // akc.d wood min_harvest_level0 -> xj:61 保持0；效率1.0
			Map.entry("obsidian", new Material(2, 1.5F, false)), // akc.obsidian min3、f()=requires_tool 非金属 -> xj:63减1=2；效率1.5
			Map.entry("copper", new Material(2, 1.75F, true)),
			Map.entry("silver", new Material(2, 1.75F, true)),
			// akc.rusted_iron：min_harvest_level 2、setMetal(true)（is_metal 恒 true）→ 等级 2；效率 1.25（xj:79-81）
			Map.entry("rusted_iron", new Material(2, 1.25F, true)),
			// akc.gold：min 2、setMetal(false) 但 is_metal 恒被置 true → 等级 2；效率 1.75（xj:91-93）
			Map.entry("gold", new Material(2, 1.75F, true)),
			// akc.f（铁）：min 3、setMetal(true) → 等级 3；效率 2.0（xj:95-97）
			Map.entry("iron", new Material(3, 2.0F, true)),
			Map.entry("mithril", new Material(4, 2.5F, true)),
			Map.entry("adamantium", new Material(5, 3.0F, true)),
			Map.entry("ancient_metal", new Material(3, 2.0F, true)));

	/** 工具类型倍率（R196 各工具 {@code getBaseHarvestEfficiency} 覆盖；未覆盖者 1.0）。
	 * 剑/刀/匕首 {@code zl.getBaseHarvestEfficiency:14-16}=2.0 → 相对基础 4.0 的倍率 0.5。
	 * 锄头 {@code yb.java:14-15} 恒 ×0.5；镰刀 {@code ItemScythe} 未覆盖 → 1.0（有效集见 {@link #SCYTHE_BLOCKS}）。 */
	private static final Map<String, Float> TYPE_MULTIPLIER = Map.ofEntries(
			Map.entry("pickaxe", 1.0F),
			Map.entry("axe", 1.0F),
			Map.entry("shovel", 1.0F),
			Map.entry("hoe", 0.5F),
			Map.entry("battleaxe", 0.75F),
			Map.entry("warhammer", 0.75F),
			Map.entry("scythe", 1.0F),
			Map.entry("sword", 0.5F),
			Map.entry("shears", 1.0F), // yx:14-17: base harvest efficiency 4.0
			Map.entry("dagger", 0.5F),
			Map.entry("knife", 0.5F),
			Map.entry("cudgel", 0.5F), // ItemCudgel.getBaseHarvestEfficiency:16-18 = 2.0 → 相对基础 4.0
			Map.entry("club", 0.5F)); // ItemClub extends ItemCudgel，未覆盖该值 → 2.0

	/**
	 * R196 斧 {@code ya.java:4-5} 的显式有效集合：材质 {cactus, clay, glass, hardened_clay, ice, pumpkin, wood}
	 * + 方块 {ladder, reeds, sandstone}。现代 {@code mineable/axe} 已含 wood 与 pumpkin/melon/carved_pumpkin/
	 * jack_o_lantern 等；此处补现代标签未覆盖的**明确 R196 对应方块**：
	 * <ul>
	 *   <li>{@code akc.s}(glass) 家族：{@code aqz.R}glass({@code aqz:54})、{@code aqz.bv}glass_pane({@code aqz:141})、
	 *       {@code aqz.bi}glowstone({@code aqz:129}，{@code aom(89, akc.s)}) —— 本集合含 {@code GLASS}/{@code GLASS_PANE}/
	 *       {@code GLOWSTONE}。</li>
	 *   <li>{@code akc.hardened_clay} 家族：{@code aqz.cD}plain hardened_clay({@code aqz:207}) 与
	 *       {@code aqz.cA}stained hardened_clay({@code aqz:201}，metadata 0-15) —— 现代 {@code TERRACOTTA}(plain) +
	 *       16 色 {@code DYED_TERRACOTTA}。</li>
	 *   <li>其余代表：{@code CACTUS}({@code akc.z})、{@code CLAY}({@code akc.A})、{@code ICE}({@code akc.w})、
	 *       {@code SANDSTONE}/{@code LADDER}/{@code SUGAR_CANE}(显式 {@code aqz.V/aK/bc})。</li>
	 * </ul>
	 * <b>未完成/不确定（不冒称严格超集）</b>：①现代 {@code mineable/axe} 含 R196 无对应的现代扩展（如 barrel/chorus/
	 * bamboo 等），但**是否构成 R196 的严格数学超集未证明**（本集合仍有已知遗漏，且旧木制内容是否全覆盖未证）；
	 * ②{@code #planks}/{@code #logs} 等**仅证明部分对应**，不证明 R196 全部旧木制方块都已覆盖；
	 * ③{@code bookshelf} 等**并非现代独有**（R196 亦存在），不得列为现代专有；
	 * ④{@code STAINED_GLASS}/{@code STAINED_GLASS_PANE}/{@code PACKED_ICE}/{@code BLUE_ICE} 等无 R196 对应，未加；
	 * ⑤是否仍有其它 {@code akc.*} 材质方块遗漏，未做穷举审计。
	 */
	private static final Set<Block> AXE_BLOCKS = Set.of(
			Blocks.SANDSTONE, Blocks.LADDER, Blocks.SUGAR_CANE, Blocks.CACTUS,
			Blocks.CLAY, Blocks.GLASS, Blocks.GLASS_PANE, Blocks.GLOWSTONE, Blocks.ICE, Blocks.PUMPKIN,
			Blocks.TERRACOTTA,
			Blocks.BEACON, // O-130: R196 akc.s(glass) family member (aqz.cf beacon id138: ana -> super(par1, akc.s)); axe effective
			Blocks.DYED_TERRACOTTA.white(), Blocks.DYED_TERRACOTTA.orange(), Blocks.DYED_TERRACOTTA.magenta(),
			Blocks.DYED_TERRACOTTA.lightBlue(), Blocks.DYED_TERRACOTTA.yellow(), Blocks.DYED_TERRACOTTA.lime(),
			Blocks.DYED_TERRACOTTA.pink(), Blocks.DYED_TERRACOTTA.gray(), Blocks.DYED_TERRACOTTA.lightGray(),
			Blocks.DYED_TERRACOTTA.cyan(), Blocks.DYED_TERRACOTTA.purple(), Blocks.DYED_TERRACOTTA.blue(),
			Blocks.DYED_TERRACOTTA.brown(), Blocks.DYED_TERRACOTTA.green(), Blocks.DYED_TERRACOTTA.red(),
			Blocks.DYED_TERRACOTTA.black());

	/**
	 * R196 锄头 {@code yb.java:4-5} 的显式有效集合：材质 {cake({@code akc.E}), crafted_snow({@code akc.y}),
	 * grass({@code akc.b}), dirt({@code akc.dirt}), sand({@code akc.p}), snow({@code akc.x})} +
	 * 方块 {carrots({@code aqz.ci}), potatoes({@code aqz.cj}), onions({@code aqz.onions})}。
	 * 现代 {@code mineable/hoe}（树叶/干草等）与 R196 完全不同，**不使用**（{@code mineableTag} 对 hoe 返回 null，
	 * **无标签回退**）——故本集合须**显式覆盖**。
	 * <p><b>S1-051 补三项 {@code akc.b}/{@code akc.p} 遗漏</b>：
	 * {@code akc.b}(grass) 家族的 {@code aqz.bD}mycelium({@code aqz:149}, {@code apk(110)} →
	 * {@code super(par1, akc.b, …)} {@code apk:8}) → {@code MYCELIUM}；
	 * {@code akc.p}(sand) 家族的 {@code aqz.bh}soul_sand({@code aqz:128}, {@code aqn(88)} → {@code akc.p} {@code aqn:3}) → {@code SOUL_SAND}、
	 * {@code aqz.K}gravel({@code aqz:47}, {@code aoo(13)} → {@code akc.p} {@code aoo:7}) → {@code GRAVEL}。
	 * <p><b>O-178 #6 补齐</b>：{@code aoo} 的 {@code nether_gravel} 子类型（{@code aoo:4}，metadata 1；同
	 * {@code aoo(13)} 类、材质 {@code akc.p}（{@code aoo:7}）⇒ 与 {@code aqz.K}gravel 同一材质桶）在端口已注册为
	 * {@code mite:nether_gravel}（{@code MiteBlocks:373-380}）⇒ 必须与 {@code GRAVEL} **同集**（锄/锹一致），
	 * 否则该方块无有效工具（MITE 方块不在现代 {@code mineable/shovel} 标签内）。旧注释"无可信现代映射 ⇒ 不新增"
	 * 已过时。
	 * {@code aqz.onions} 无可信映射（见 {@link #SHOVEL_BLOCKS}）；其余 {@code akc.*} 材质未穷举。
	 */
	private static final Set<Block> HOE_BLOCKS = Set.of(
			Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.PODZOL, Blocks.FARMLAND,
			Blocks.GRASS_BLOCK, Blocks.MYCELIUM, Blocks.SAND, Blocks.RED_SAND, Blocks.SOUL_SAND,
			Blocks.GRAVEL, MiteBlocks.NETHER_GRAVEL, Blocks.SNOW, Blocks.SNOW_BLOCK, Blocks.CAKE, Blocks.CARROTS,
			Blocks.POTATOES);

	/**
	 * R196 镰刀 {@code ItemScythe.java:1-6} 的显式有效集合：仅 {@code addBlocksEffectiveAgainst(aqz.ac, aqz.aE)}，
	 * 即 tallgrass（{@code aqz.java:65}）与 wheat（{@code aqz.java:99}）。
	 * <b>镰刀不继承 {@code yb}（锄头）</b>（{@code ItemScythe extends xj}），不得复用 {@link #HOE_BLOCKS}。
	 * tallgrass 合法元数据仅 1=Grass、2=Fern（{@code aqv.getMetadataNotes:39-40}、{@code aqv.isValidMetadata:44-45}
	 * 为 {@code metadata>=1 && <3}）；纹理名数组里的 "deadbush" 是遗留项，metadata 0 不合法，**不映射**。
	 * 真正的枯灌木是独立方块 {@code aqz.ad}（{@code aqz.java:66}，id32，{@code ant} 类），不在 {@code ItemScythe} 有效集内。
	 * 本项映射：tallgrass → 现代 {@code short_grass}/{@code fern}；wheat → {@code minecraft:wheat}。
	 * 命名映射：本项目 {@code mite:<material>_scythe} ↔ R196 {@code ItemScythe}（基础攻击 1、耐久部件 2、工具类型 "scythe"）。
	 */
	private static final Set<Block> SCYTHE_BLOCKS = Set.of(
			Blocks.SHORT_GRASS, Blocks.FERN, Blocks.WHEAT);

	/**
	 * R196 锹 {@code ItemShovel.java:4-5} 的**无条件**显式有效集合：材质 {cake({@code akc.E}), clay({@code akc.A}),
	 * crafted_snow({@code akc.y}), grass({@code akc.b}), dirt({@code akc.dirt}), sand({@code akc.p}), snow({@code akc.x})}
	 * + 方块 {carrots({@code aqz.ci}, {@code aqz:180}), potatoes({@code aqz.cj}, {@code aqz:181}),
	 * glass_pane({@code aqz.bv}, {@code aqz:141})}。
	 * <p>现代 {@code mineable/shovel} 已含 clay/dirt/grass_block/sand/snow/snow_block 等；此处补现代标签未覆盖的
	 * **明确 R196 对应方块**：{@code CARROTS}、{@code POTATOES}、{@code GLASS_PANE}（玻璃板**不套**金属条件，
	 * 见 {@code ItemShovel:5} 显式加入）、{@code CAKE}（{@code akc.E}，{@code anh.java:7} 蛋糕方块材质）。
	 * <p><b>金属条件另列</b>：{@code aqz.R}glass 仅在 {@code material.isMetal()} 时加入（{@code ItemShovel:6-8}）——
	 * 见 {@link #r196ExtraBlock} 的 {@code shovel} 分支。
	 * <p><b>未加/未完成</b>：{@code aqz.onions}（{@code aqz:258} BlockOnion）项目**无可信现代映射** → 仅登记；
	 * 其它 {@code akc.*} 材质方块未穷举。
	 */
	private static final Set<Block> SHOVEL_BLOCKS = Set.of(
			Blocks.GLASS_PANE, Blocks.CARROTS, Blocks.POTATOES, Blocks.CAKE, MiteBlocks.NETHER_GRAVEL);

	/**
	 * R196 镐 {@code yn.java:4-29} 有效材质包含 {@code akc.A}(clay)、{@code akc.s}(glass)、{@code akc.w}(ice)、
	 * {@code akc.q}(circuits)。
	 * 现代 {@code mineable/pickaxe}（镐/战锤共享基础标签）**实际展开**（含间接标签成员，非只查字符串；
	 * 输入 JAR SHA256 {@code F909CABC5572D00F3F6077D1D07304DB228E3AFFE056F2C40DBC5D0BF710E874}，可复查脚本见
	 * {@code reference/single-port/validation/20261009-s1-052/expand_pickaxe.ps1}、
	 * {@code …/20261009-s1-053/expand_pickaxe.ps1}、{@code …/20261009-s1-054/expand_pickaxe.ps1}、
	 * {@code …/20261009-s1-055/expand_pickaxe.ps1}）**已含** {@code ice}
	 * （{@code packed_ice}/{@code blue_ice} 亦在其中），**不含** {@code glass}/{@code glass_pane}/{@code glowstone}/
	 * {@code clay}、六个电路方块、四个火把、梯子、空花盆、五种旧头颅及九种旧盆栽。故本集合 = 现代标签**明确缺失**的 R196 基础材质方块：
	 * <ul>
	 *   <li>{@code akc.s}(glass) 家族：{@code aqz.R}glass({@code aqz:54}, {@code aol(20, akc.s, …)})、
	 *       {@code aqz.bv}glass_pane({@code aqz:141}, {@code aqy(102, …, akc.s, …)})、
	 *       {@code aqz.bi}glowstone({@code aqz:129}, {@code aom(89, akc.s)})；</li>
	 *   <li>{@code akc.A}(clay)：{@code aqz.bb}clay({@code aqz:122}, {@code anl(82)} → {@code akc.A})；</li>
	 *   <li>{@code akc.q}(circuits, {@code akc:57}) 家族（S1-052）：{@code aqz.aA}redstone_wire({@code aqz:95}, {@code aqb:15})、
	 *       {@code aqz.bm}/{@code aqz.bn}repeater off/on({@code aqz:133-134}, {@code aqf} extends {@code anv}, {@code anv:7})、
	 *       {@code aqz.cq}/{@code aqz.cr}comparator off/on({@code aqz:188-189}, {@code anp} extends {@code anv})、
	 *       {@code aqz.aO}lever({@code aqz:109}, {@code apb:3})、
	 *       {@code aqz.bY}tripwire_hook({@code aqz:170}, {@code ark:5})、{@code aqz.bZ}tripwire({@code aqz:171}, {@code arl:10})；</li>
	 *   <li>{@code akc.q} 火把家族（S1-053）：{@code aqz.av}普通火把({@code aqz:90}, {@code arg(50)}, {@code arg:5} → {@code akc.q})、
	 *       {@code aqz.aU}/{@code aqz.aV}红石火把 off/on({@code aqz:115-116}, {@code apn} extends {@code arg})——
	 *       覆盖 {@code TORCH}/{@code WALL_TORCH}/{@code REDSTONE_TORCH}/{@code REDSTONE_WALL_TORCH}。</li>
	 *   <li>{@code akc.q} 其它旧方块（S1-054）：{@code aqz.aK}ladder({@code aqz:105}, {@code aoy(65)}, {@code aoy:3} → {@code akc.q})、
	 *       {@code aqz.ch}flower_pot({@code aqz:179}, {@code aoj(140)}, {@code aoj:5} → {@code akc.q})、
	 *       {@code aqz.cl}skull({@code aqz:183}, {@code aqk(144)}, {@code aqk:3} → {@code akc.q})——
	 *       覆盖 {@code LADDER}/{@code FLOWER_POT}（**空花盆**；potted 内容映射未定，仅登记）及头颅
	 *       {@code SKELETON_SKULL}/{@code SKELETON_WALL_SKULL}/{@code WITHER_SKELETON_SKULL}/{@code WITHER_SKELETON_WALL_SKULL}/
	 *       {@code ZOMBIE_HEAD}/{@code ZOMBIE_WALL_HEAD}/{@code PLAYER_HEAD}/{@code PLAYER_WALL_HEAD}/
	 *       {@code CREEPER_HEAD}/{@code CREEPER_WALL_HEAD}。</li>
	 *   <li>{@code akc.q} 旧盆栽子集（S1-055）：花盆**整块**材质 {@code q}（{@code aoj:5}），内容按
	 *       {@code aoj.p_:126-154}（合法 metadata 0..12，{@code aoj.isValidMetadata:24-25}）与放置映射 {@code aoj.a:157-204}：
	 *       metadata 3/4/5/6 → {@code aqz.D} 树苗子类型 {@code {oak(0),spruce(1),birch(2),jungle(3)}}（{@code aqi(6)}, {@code aqi:4}）→
	 *       {@code POTTED_OAK_SAPLING}/{@code POTTED_SPRUCE_SAPLING}/{@code POTTED_BIRCH_SAPLING}/{@code POTTED_JUNGLE_SAPLING}；
	 *       metadata 7 → {@code aqz.al} 红蘑菇（{@code aqz:80}, {@code apj(40)}）→ {@code POTTED_RED_MUSHROOM}；
	 *       metadata 8 → {@code aqz.ak} 棕蘑菇（{@code aqz:79}, {@code apj(39)}）→ {@code POTTED_BROWN_MUSHROOM}；
	 *       metadata 9 → {@code aqz.ba} 仙人掌（{@code aqz:121}, {@code ang(81)}）→ {@code POTTED_CACTUS}；
	 *       metadata 10 → {@code aqz.ad} 枯灌木（{@code aqz:66}, {@code ant(32)}）→ {@code POTTED_DEAD_BUSH}；
	 *       metadata 11 → {@code aqz.ac} 高草子类型 fern(2)（{@code aqv(31)}, {@code aqv:2}）→ {@code POTTED_FERN}。**共九项**。</li>
	 *   <li>{@code akc.q} 花卉盆栽子集（S1-056）：普通花盆 {@code aoj.p_}: case 1 → {@code aqz.aj} 子类型 0（rose）、
	 *       case 2 → {@code aqz.ai} **dandelion**（{@code aqz:77}, {@code ane(37)}, {@code .c("dandelion")}, {@code .d("flowers/dandelion")}）；
	 *       {@code BlockFlowerPotMulti}({@code aqz:277}, {@code BlockFlowerPotMulti(248)}, extends {@code aoj}) 合法花种
	 *       （{@code :21-23} = 非0 且 {@code aj.isValidMetadata}）取自 {@code BlockFlowerMulti.types}({@code :4-10})
	 *       = {@code {rose(0), orchid(1), allium(2), -, -, tulip(5), -, dahlia(7), daisy(8)}}：
	 *       2026-10-15（GM §3「一律移除」）后 vanilla 花卉盆栽载体已移除 ⇒ 改指端口忠实载体 {@code mite:potted_*}
	 *       （7 种花各自一方块，见 {@link #isR196PickaxeBlock}）。</li>
	 * </ul>
	 * <p>{@code akc.w}(ice)：{@code aqz.aY}ice({@code aqz:119}, {@code aov} → {@code akc.w})——现代标签**已覆盖**，**未加入**。
	 * 镐与战锤**共同**获得本基础补集；战锤另有独有 {@link #WARHAMMER_BLOCKS}（E/B），**普通镐不获得**。
	 * <p><b>状态/挂载映射</b>：R196 中继器/比较器为**独立亮灭方块 ID**（93/94、149/150），现代为**单方块 powered 状态**；
	 * 火把/红石火把为**单方块 + 元数据朝向**，现代拆为**地面/挂墙两块**（{@code TORCH}/{@code WALL_TORCH}、
	 * {@code REDSTONE_TORCH}/{@code REDSTONE_WALL_TORCH}）。集合按**方块身份**匹配 → **亮/灭、地面/挂墙各态均有效，
	 * 不受现代 powered 状态误限**；**不因挂墙方块无独立物品而遗漏**。
	 * <p><b>材质归类（S1-053/054 更正）</b>：{@code akc.q} = R196 材质名 {@code "circuits"}（{@code akc:57}），
	 * **非按现代功能筛选**——其成员除电路元件（红石线/中继器/比较器/拉杆/绊线（钩）/火把）外，**还包括**
	 * 梯子/空花盆/旧头颅等**非现代电路用途的旧方块**（上述已核示例）。**不可**把 {@code akc.q} 收窄为「仅现代电路元件」。
	 * 另：红石灯 {@code aqd:7}= {@code akc.t}、红石块 {@code apu:3}= {@code akc.redstone}、红石矿 {@code aqc:7}= {@code akc.stone}
	 * ——**不属于 {@code akc.q}**。
	 * <p><b>头颅类型证据（S1-054）</b>：头类型存于**方块实体** {@code asn.SkullType}（{@code asn:9/17}，int）
	 * 而非方块元数据（元数据仅 1=地面/2-5=挂墙，{@code aqk.isValidMetadata:13-14}）；合法种类由物品子类型给出
	 * {@code zb:4-5} = {@code {skeleton(0), wither(1), zombie(2), char/steve(3, 玩家), creeper(4)}}。
	 * **仅**映射这五种地面/挂墙对应；现代 {@code DRAGON_HEAD}/{@code PIGLIN_HEAD} 等**无 canonical 依据 → 不加**。
	 * <p><b>盆栽内容证据（S1-055）</b>：花盆方块材质 {@code akc.q}（{@code aoj:5}），合法 metadata 0..12
	 * （{@code aoj.isValidMetadata:24-25}）；内容表 {@code aoj.p_:126-154} 与放置判定 {@code aoj.a:157-204} 一致，
	 * 覆盖 metadata 3..11 九种：树苗（{@code aqz.D} 4 子类型）、红/棕蘑菇（{@code aqz.al}/{@code ak}）、
	 * 仙人掌（{@code aqz.ba}）、枯灌木（{@code aqz.ad}）、蕨（{@code aqz.ac} fern(2)）。整块花盆按 {@code q} 有效，
	 * **不**按其中植物材质。**元数据 1/2（花）与 {@code BlockFlowerPotMulti} 见 S1-056；12（凋零木）及现代新增盆栽
	 * （{@code POTTED_ACACIA_SAPLING}/{@code POTTED_DARK_OAK_SAPLING}/{@code POTTED_WITHER_ROSE} 等）仅登记**。
	 * <p><b>花卉盆栽证据与未知（S1-056）</b>：花盆整块材质 {@code q}（{@code aoj:5}；{@code BlockFlowerPotMulti} 继承）。
	 * 内容 {@code aoj.p_:126-154}：1→{@code aqz.aj} rose(子类型0)、2→{@code aqz.ai} dandelion；放置 {@code aoj.a:157-204} 一致。
	 * {@code BlockFlowerMulti:4-10} 合法花种 {@code 0/1/2/5/7/8} = rose/orchid/allium/tulip/dahlia/daisy（{@code :46-48}）；
	 * {@code BlockFlowerPotMulti:1} extends {@code aoj}、{@code :21-23} 非0合法、{@code :91-96} 内容/放入（rose 由普通盆表示，{@code :17}）。
	 * **已证实并加入**：R196 花盆（{@code aoj(140)} + {@code BlockFlowerPotMulti(248)}，整块材质 {@code q}）的
	 * 7 种花内容 → 端口 {@code mite:potted_*}（rose/orchid/allium/tulip/dahlia/daisy/dandelion）。
	 * <b>2026-10-15 载体切换</b>：vanilla {@code minecraft:potted_*} 无 R196 依据（GM §3「一律移除」）⇒ 不再引用
	 * {@code POPPY}/{@code POPPY} 之类现代名称；端口自承载 {@code mite:potted_*}（{@code MiteBlocks.POTTED}）。
	 */
	private static final Set<Block> PICKAXE_BLOCKS = Set.of(
			Blocks.GLASS, Blocks.GLASS_PANE, Blocks.GLOWSTONE, Blocks.CLAY,
			Blocks.REDSTONE_WIRE, Blocks.REPEATER, Blocks.COMPARATOR, Blocks.LEVER,
			Blocks.TRIPWIRE_HOOK, Blocks.TRIPWIRE,
			Blocks.TORCH, Blocks.WALL_TORCH, Blocks.REDSTONE_TORCH, Blocks.REDSTONE_WALL_TORCH,
			Blocks.LADDER, Blocks.FLOWER_POT,
			Blocks.SKELETON_SKULL, Blocks.SKELETON_WALL_SKULL,
			Blocks.WITHER_SKELETON_SKULL, Blocks.WITHER_SKELETON_WALL_SKULL,
			Blocks.ZOMBIE_HEAD, Blocks.ZOMBIE_WALL_HEAD,
			Blocks.PLAYER_HEAD, Blocks.PLAYER_WALL_HEAD,
			Blocks.CREEPER_HEAD, Blocks.CREEPER_WALL_HEAD,
			Blocks.POTTED_OAK_SAPLING, Blocks.POTTED_SPRUCE_SAPLING,
			Blocks.POTTED_BIRCH_SAPLING, Blocks.POTTED_JUNGLE_SAPLING,
			Blocks.POTTED_RED_MUSHROOM, Blocks.POTTED_BROWN_MUSHROOM,
			Blocks.POTTED_CACTUS, Blocks.POTTED_DEAD_BUSH, Blocks.POTTED_FERN);
			// 2026-10-15（GM §3「一律移除」）：R196 花卉盆栽（aoj.p_ 的 rose/dandelion + BlockFlowerPotMulti 的 6 花种）
			// 的 vanilla `minecraft:potted_*` 载体**已全部移除** ⇒ 改指端口忠实载体 `mite:potted_*`
			// （`MiteBlocks.POTTED`）。R196 花盆整块材质 `akc.q` ⇒ 镐有效；见 `isR196PickaxeBlock`。

	/**
	 * R196 战锤 {@code ItemWarHammer.java:1-4}（{@code extends yn} 基础之上）**额外**有效材质
	 * {@code {akc.E cake, akc.B pumpkin}}：`akc.E` → 蛋糕方块（{@code anh.java:7}）；`akc.B` →
	 * 南瓜/南瓜灯/西瓜（{@code apy}：{@code aqz.bf} pumpkin({@code aqz:126})、
	 * {@code aqz.bk} lit pumpkin/jack-o-lantern({@code aqz:131})；{@code apg}：{@code aqz.bw} melon({@code aqz:142})）。
	 * <p>现代 {@code mineable/pickaxe}（战锤基础标签）**不含**以上五项；本集合**仅战锤**补入，
	 * **不并入普通镐**（{@code yn}）分支。
	 * <p><b>映射说明（依 S1-049 审核更正）</b>：R196 {@code apy:8-30} 为单一 pumpkin 类
	 * （{@code aqz.bf} 未点亮 / {@code aqz.bk} lit），{@code apy:17-29} 元数据**仅朝向 0..3**
	 * （{@code getMetadataNotes:17-25}/{@code isValidMetadata:28-30}），**不存在已证实的雕刻/未雕刻状态开关**。
	 * 现代拆分为 {@code PUMPKIN}/{@code CARVED_PUMPKIN} 是**一对多 API 适配**，**不是**旧雕刻状态转换的忠实重现；
	 * 本集合仅保留两方块作为战锤 {@code akc.B} 适配有效性，**雕刻机制未审**。
	 */
	private static final Set<Block> WARHAMMER_BLOCKS = Set.of(Blocks.CAKE);

	/**
	 * R196 木棒/木棍棒 {@code ItemCudgel.java:6} 显式有效材质
	 * {@code {akc.E cake, akc.v coral, akc.s glass, akc.w ice, akc.B pumpkin}}。
	 * 映射：{@code akc.E}→{@code CAKE}；{@code akc.s}→{@code GLASS}/{@code GLASS_PANE}/{@code GLOWSTONE}（同镐补集）；
	 * {@code akc.w}→{@code ICE}；{@code akc.B}→{@code PUMPKIN}/{@code CARVED_PUMPKIN}/{@code JACK_O_LANTERN}/{@code MELON}（同战锤）。
	 * <p><b>未映射（登记）</b>：{@code akc.v}("coral") 在 R196 1.6.4 无对应方块（珊瑚为 1.13 内容）→ **不新增**。
	 * {@code ItemClub extends ItemCudgel} 未扩展有效材质 → 共用本集合；{@code ItemCudgel:8-9} 工具类型 "cudgel"/"club"。
	 */
	private static final Set<Block> CUDGEL_BLOCKS = Set.of(
			Blocks.CAKE, Blocks.GLASS, Blocks.GLASS_PANE, Blocks.GLOWSTONE, Blocks.ICE);

	public static final float BASE_EFFICIENCY = 4.0F;

	/** 解析手持/查询物品是否为 MITE 工具（{@code mite:<material>_<type>}，或 R196 用原版 id 的
	 * 铁/金/木 基础工具与剪刀 —— {@code yc.i}/{@code yc.s}/{@code yc.u}/{@code yc.J}/{@code yc.K}/{@code yc.L}/
	 * {@code yc.T}/{@code yc.I}/{@code yc.bg} 等即原版物品 id，MITE 仅重映射其行为）。 */
	public static Tool of(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}

		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null) {
			return null;
		}

		if (!"mite".equals(id.getNamespace())) {
			return vanillaTool(stack);
		}

		String path = id.getPath();

		for (Map.Entry<String, Material> entry : MATERIALS.entrySet()) {
			String prefix = entry.getKey() + "_";

			if (path.startsWith(prefix)) {
				String type = path.substring(prefix.length());

				if (TYPE_MULTIPLIER.containsKey(type) || "hatchet".equals(type) || "mattock".equals(type)) {
					return new Tool(entry.getValue(), type);
				}
			}
		}

		return null;
	}

	/**
	 * R196 用**原版物品 id** 保留的工具（{@code yc} 中以 {@code akc.f}/{@code akc.gold}/{@code akc.d} 构造、
	 * id 与原版相同者）：铁 镐/锹/斧/锄/剑（{@code yc.i=1}/{@code h}/{@code j}/{@code R}/{@code s=11}）、
	 * 金 镐/锹/斧/锄/剑（{@code yc.K=29}/{@code J=28}/{@code L=30}/{@code T=38}/{@code I=27}）、
	 * 木 锹（{@code yc.u=13}）、剪刀（{@code yc.bg}=原版 shears）。
	 */
	private static Tool vanillaTool(ItemStack stack) {
		if (!"minecraft".equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) {
			return null;
		}

		String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		Material iron = MATERIALS.get("iron");
		Material gold = MATERIALS.get("gold");
		Material wood = MATERIALS.get("wood");

		return switch (path) {
			case "iron_pickaxe" -> new Tool(iron, "pickaxe");
			case "iron_shovel" -> new Tool(iron, "shovel");
			case "iron_axe" -> new Tool(iron, "axe");
			case "iron_hoe" -> new Tool(iron, "hoe");
			case "iron_sword" -> new Tool(iron, "sword");
			case "golden_pickaxe" -> new Tool(gold, "pickaxe");
			case "golden_shovel" -> new Tool(gold, "shovel");
			case "golden_axe" -> new Tool(gold, "axe");
			case "golden_hoe" -> new Tool(gold, "hoe");
			case "golden_sword" -> new Tool(gold, "sword");
			case "wooden_shovel" -> new Tool(wood, "shovel");
			case "shears" -> new Tool(iron, "shears");
			default -> null;
		};
	}

	public static float typeMultiplier(String type) {
		if ("hatchet".equals(type)) return 0.5F; // ItemHatchet.getBaseHarvestEfficiency
		if ("mattock".equals(type)) return 0.75F; // ItemMattock.getBaseHarvestEfficiency
		return TYPE_MULTIPLIER.getOrDefault(type, 1.0F);
	}

	/**
	 * R196 用原版 id 保留的工具的耐久（{@code xj.getMultipliedDurability:38-40} =
	 * {@code 4.0 × getNumComponentsForDurability() × material.durability × 100}）：
	 * 铁 镐/斧 4×3×8×100=9600、锹 4×1×8×100=3200、锄/剑 4×2×8×100=6400；
	 * 金 镐/斧 4×3×4×100=4800、锹 1600、锄/剑 3200；原版剪刀（{@code yc.bg}，铁）6400；木锹（{@code yc.u}）200。
	 */
	public static int vanillaBaseDurability(ItemStack stack, int fallback) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null || !"minecraft".equals(id.getNamespace())) {
			return fallback;
		}

		String path = id.getPath();

		// R196 wh.getMultipliedDurability:32-38 = 部件数 × 材质耐久 × (锁链 ? 1 : 2)。
		// 部件数取自 ItemHelmet/ItemCuirass/ItemLeggings/ItemBoots.getNumComponentsForDurability（5/8/7/4）；
		// 材质耐久取自 EnumEquipmentMaterial（leather 1.0 / gold 4.0 / iron 8.0 / diamond 16.0），
		// 链甲（mc:chainmail_*）用 iron 材质且不乘 2。
		for (java.util.Map.Entry<String, Integer> piece : R196_ARMOR_COMPONENTS.entrySet()) {
			if (path.endsWith("_" + piece.getKey())) {
				String materialName = path.substring(0, path.length() - piece.getKey().length() - 1);
				Integer materialDurability = R196_ARMOR_MATERIAL_DURABILITY.get(materialName);

				if (materialDurability != null) {
					boolean chainMail = "chainmail".equals(materialName);
					return piece.getValue() * materialDurability * (chainMail ? 1 : 2);
				}
			}
		}

		return switch (path) {
			case "bow" -> 32; // wp:19, wooden reinforcement only
			case "flint_and_steel" -> 16; // yc.k = new xw(3); xw.<init>:6 e(16)
			case "iron_pickaxe", "iron_axe" -> 9600;
			case "iron_shovel" -> 3200;
			case "iron_hoe", "iron_sword" -> 6400;
			case "golden_pickaxe", "golden_axe" -> 4800;
			case "golden_shovel" -> 1600;
			case "golden_hoe", "golden_sword" -> 3200;
			case "shears" -> 6400;
			case "wooden_shovel" -> 200;
			default -> fallback;
		};
	}

	/** R196 护甲部件数（{@code ItemHelmet/ItemCuirass/ItemLeggings/ItemBoots.getNumComponentsForDurability()}）。 */
	private static final java.util.Map<String, Integer> R196_ARMOR_COMPONENTS =
			java.util.Map.of("helmet", 5, "chestplate", 8, "leggings", 7, "boots", 4);

	/** R196 {@code EnumEquipmentMaterial.durability}（护甲材质；链甲用 iron 材质 + 锁链标记）。 */
	private static final java.util.Map<String, Integer> R196_ARMOR_MATERIAL_DURABILITY =
			java.util.Map.of("leather", 1, "gold", 4, "golden", 4, "iron", 8, "chainmail", 8, "diamond", 16);

	/**
	 * R196 用原版 id 保留的工具的**合计攻击**（{@code xj.getCombinedDamageVsEntity:46-50} =
	 * {@code getBaseDamageVsEntity() + material.getDamageVsEntity()}）：
	 * 铁 镐 2+4=6 / 锹 1+4=5 / 斧 3+4=7 / 锄 1+4=5 / 剑 4+4=8；金 镐 2+2=4 / 锹 1+2=3 / 斧 3+2=5 / 锄 1+2=3 / 剑 4+2=6；
	 * 原版剪刀（{@code yx} 基础 0）0+4=4；木锹（{@code akc.d} 材质 0）1+0=1。未映射返回 {@code null}。
	 */
	public static Float vanillaCombinedDamage(ItemStack stack) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

		if (id == null || !"minecraft".equals(id.getNamespace())) {
			return null;
		}

		return switch (id.getPath()) {
			case "iron_pickaxe" -> 6.0F;
			case "iron_shovel" -> 5.0F;
			case "iron_axe" -> 7.0F;
			case "iron_hoe" -> 5.0F;
			case "iron_sword" -> 8.0F;
			case "golden_pickaxe" -> 4.0F;
			case "golden_shovel" -> 3.0F;
			case "golden_axe" -> 5.0F;
			case "golden_hoe" -> 3.0F;
			case "golden_sword" -> 6.0F;
			case "shears" -> 4.0F;
			case "wooden_shovel" -> 1.0F;
			default -> null;
		};
	}

	/**
	 * 玩家近战基础伤害替换：R196 合计攻击 = 基础 + 材质；现代为「玩家 1.0 + 物品自身 modifier」，
	 * 故只替换**物品部分**（保留力量/药水等其它 ATTACK_DAMAGE modifier）。
	 */
	public static double r196AttackDamage(ItemStack stack, double original) {
		Float r196 = vanillaCombinedDamage(stack);

		if (r196 == null) {
			return original;
		}

		double vanillaItem = stack.getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
				net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
				.compute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 0.0,
						net.minecraft.world.entity.EquipmentSlot.MAINHAND);

		return original - vanillaItem + r196;
	}

	/**
	 * R196 **力量/虚弱属性通道**（L-9b-1）——canonical 逐行：
	 * <ul>
	 *   <li>{@code ni:13} 力量：{@code .a(tp.e, uuid, 0.4, 1)}（{@code tp.e}=ATTACK_DAMAGE，**op1** {@code +0.4}）；
	 *       {@code ni:26} 虚弱：{@code .a(tp.e, uuid, -0.4, 1)}（**op1** {@code −0.4}）。</li>
	 *   <li>级数折算 {@code ni:238-239}：{@code amount = mod.d() * (amplifier + 1)}。</li>
	 *   <li>op1 语义 {@code ox:129-147}（{@code AttributeInstance.g()}）：{@code var1 = base + Σop0}；
	 *       {@code var7 = var1}；{@code for(op1) var7 += var1 * amount} ⇒ op1 对 **(base+op0)** 再乘；末尾 {@code this.b.a(var7)} 夹取。</li>
	 *   <li>玩家 {@code tp.e} 基础 = {@code 1.0}（{@code uf:91 setEntityAttribute(tp.e, 1.0)}），物品伤害为 op0；
	 *       消费点 {@code uf:1145 float damage = (float)this.a(tp.e).e();}（{@code uf.calcRawMeleeDamageVs:1140-1145}）。</li>
	 * </ul>
	 * ⇒ R196 近战 = {@code (1.0 + 物品) * (1 + 0.4×(strAmp+1) − 0.4×(weakAmp+1))}，**下限 0 夹取**（{@code tp.e} 范围下限 0.0）。
	 *
	 * <p>现代 {@code STRENGTH}({@code +3.0 ADD_VALUE}) / {@code WEAKNESS}({@code -4.0 ADD_VALUE})
	 * （{@code MobEffects.java:41-74}）**数值/通道皆不同** ⇒ 其属性修饰符已由 {@link com.mite.mixin.R196SpeedModifierSuppressionMixin}
	 * 抑制（对玩家），本方法在此补 R196 的乘性项。**未游戏验证**。
	 */
	public static double applyR196MeleePotionFactor(net.minecraft.world.entity.player.Player player, double damage) {
		double op1 = 0.0;
		net.minecraft.world.effect.MobEffectInstance strength =
				player.getEffect(net.minecraft.world.effect.MobEffects.STRENGTH);

		if (strength != null) {
			op1 += 0.4 * (strength.getAmplifier() + 1);
		}

		net.minecraft.world.effect.MobEffectInstance weakness =
				player.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);

		if (weakness != null) {
			op1 -= 0.4 * (weakness.getAmplifier() + 1);
		}

		return Math.max(0.0, damage * (1.0 + op1));
	}

	/**
	 * R196 工具/物品的 {@code getReachBonus()}（{@code yc:1019-1021}）：
	 * {@code xj} 构造默认 **0.75**（镐/斧/锹/锄/剑/战锤/鹤嘴锄/战斧未覆盖 → 0.75）；
	 * 覆盖值：小刀 {@code ItemKnife:4} 0.25、木棒 {@code ItemCudgel:5} 0.25、
	 * 匕首 {@code ItemDagger:4} 0.5、短柄斧 {@code ItemHatchet:4} 0.5、狼牙棒 {@code ItemClub:4} 0.5、
	 * 镰刀 {@code ItemScythe:5} 1.0、剪刀 {@code yx:6} 0.5；物品：木棍 {@code yc.F} 0.5、骨头 {@code yc.aZ} 0.5。
	 * 未映射返回 {@code 0}。
	 */
	public static float reachBonus(ItemStack stack) {
		Tool tool = of(stack);

		if (tool == null) {
			Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

			if (id == null || !"minecraft".equals(id.getNamespace())) {
				return 0.0F;
			}

			return switch (id.getPath()) {
				case "stick", "bone" -> 0.5F;
				default -> 0.0F;
			};
		}

		return switch (tool.type()) {
			case "knife", "cudgel" -> 0.25F;
			case "dagger", "hatchet", "club", "shears" -> 0.5F;
			case "scythe" -> 1.0F;
			default -> 0.75F;
		};
	}

	/** 工具类型对应的现代 {@code mineable} 标签族（近似 R196 materials_effective_against）。
	 * 锄头/镰刀返回 {@code null}，分别仅用 {@link #HOE_BLOCKS} / {@link #SCYTHE_BLOCKS} 显式集合
	 * （现代 hoe 标签与 R196 不符；镰刀在 R196 中只对 tallgrass/wheat 有效）。 */
	private static TagKey<Block> mineableTag(String type) {
		return switch (type) {
			case "pickaxe", "warhammer" -> BlockTags.MINEABLE_WITH_PICKAXE;
			case "axe", "battleaxe", "hatchet" -> BlockTags.MINEABLE_WITH_AXE;
			case "shovel", "mattock" -> BlockTags.MINEABLE_WITH_SHOVEL;
			default -> null;
		};
	}

	/**
	 * R196 熔炉方块按材料进入工具有效集（canonical：clay 熔炉 = {@code akc.A}(clay) ⇒ 斧/铲；
	 * hardened_clay 熔炉 = {@code akc.hardened_clay} ⇒ 斧；sandstone 熔炉 = {@code akc.p}(sand) ⇒ 锄/铲）。
	 * 依据：{@code MiteBlocks.registerFurnace:302-316}（方块 id {@code mite:furnace_<kind>}），
	 * 材料→工具有效集见 {@code ya.java:4-5} / {@code yb.java:4-5} / {@code ItemShovel.java:4-5}（O-130）。
	 */
	private static boolean isR196FurnaceOf(BlockState state, String kind) {
		if (!MiteBlocks.FURNACES.contains(state.getBlock())) {
			return false;
		}
		Identifier key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		if (key == null) return false; // OPT-13: no concatenation
		String path = key.getPath();
		return path.length() == 8 + kind.length() && path.startsWith("furnace_") && path.endsWith(kind);
	}
	/** R196 apy:8-13 and apg: constructor material akc.B, including the port's worldgen carriers. */
	private static boolean isPumpkinMaterial(BlockState state) {
		return state.is(Blocks.PUMPKIN) || state.is(Blocks.CARVED_PUMPKIN)
				|| state.is(Blocks.JACK_O_LANTERN) || state.is(Blocks.MELON)
				|| state.is(MiteBlocks.R196_DIRECTIONAL_PUMPKIN) || state.is(MiteBlocks.R196_LIT_DIRECTIONAL_PUMPKIN);
	}

	/** 该工具类型在现代标签之外的 R196 显式有效方块。 */
	private static boolean r196ExtraBlock(Tool tool, BlockState state) {
		return switch (tool.type()) {
			// canonical yn.java:4-29 镐基础材质 akc.A(clay)/akc.s(glass)/akc.w(ice)；现代 pickaxe 标签实际展开
			// 仅缺 glass/glass_pane/glowstone/clay（ice 已覆盖）——镐与战锤共享本基础补集。
			case "pickaxe" -> isR196PickaxeBlock(state);
			case "axe", "battleaxe", "hatchet" -> isPumpkinMaterial(state) || AXE_BLOCKS.contains(state.getBlock()) || isR196SandstoneV(state)
					|| isR196FurnaceOf(state, "clay") || isR196FurnaceOf(state, "hardened_clay");
			case "hoe" -> HOE_BLOCKS.contains(state.getBlock()) || state.is(MiteBlocks.ONIONS)
					|| isR196FurnaceOf(state, "sandstone");
			case "scythe" -> SCYTHE_BLOCKS.contains(state.getBlock());
			// canonical ItemShovel:5 无条件显式 {carrots, potatoes, glass_pane} + 材质 cake；
			// ItemShovel:6-8 仅 material.isMetal() 时才加入 aqz.R(glass) —— 玻璃单列，玻璃板不套此条件。
			case "shovel", "mattock" -> SHOVEL_BLOCKS.contains(state.getBlock())
					|| state.is(MiteBlocks.ONIONS)
					|| (state.is(Blocks.GLASS) && tool.material().metal())
					|| isR196FurnaceOf(state, "clay") || isR196FurnaceOf(state, "sandstone");
			// canonical ItemWarHammer:4 在 yn 之外额外加入 akc.E(蛋糕)/akc.B(南瓜/南瓜灯/西瓜)，并继承镐基础补集；
			// **仅战锤**——普通镐（pickaxe）不获得 WARHAMMER_BLOCKS（E/B），战锤不额外获得普通镐所无者之外内容。
			case "warhammer" -> isR196PickaxeBlock(state)
					|| isPumpkinMaterial(state) || WARHAMMER_BLOCKS.contains(state.getBlock());
			// canonical ItemCudgel:4-5 addMaterialsEffectiveAgainst({akc.E, akc.v, akc.s, akc.w, akc.B})；
			// ItemClub extends ItemCudgel 无覆写 ⇒ 同集合（端口 CUDGEL_BLOCKS，此前**未接线**）。
			case "cudgel", "club" -> isPumpkinMaterial(state) || CUDGEL_BLOCKS.contains(state.getBlock());
			// canonical yx.java:4-6（剪刀）：addMaterialsEffectiveAgainst({n=cloth, tree_leaves, k=plants, l=vine, F=web})
			// + addBlocksEffectiveAgainst({aqz.bZ=tripwire})；O-194 `yx`：此前 shears 无任何分支 ⇒ 挖掘速度恒 0。
			case "shears" -> state.is(BlockTags.LEAVES) || isKnifePlantMaterial(state)
					|| state.is(Blocks.COBWEB) || state.is(Blocks.TRIPWIRE);
			default -> false;
		};
	}

	/**
	 * R196 镐基础补集（{@link #PICKAXE_BLOCKS}）∪ R196 花卉盆栽载体（`akc.q`；端口 `mite:potted_*`）。
	 * 盆栽块按运行时集判定（`MiteBlocks.POTTED` 在注册期填充，晚于本类静态初始化 ⇒ 不能进 `Set.of`）。
	 */
	private static boolean isR196PickaxeBlock(BlockState state) {
		return PICKAXE_BLOCKS.contains(state.getBlock()) || MiteBlocks.isR196Potted(state.getBlock())
				|| state.is(BlockTags.BUTTONS); // A-08: 按钮 id77 aqr/id143 arr = akc.q(circuits) ∈ yn.java:8
	}

	private static boolean isAxeFamily(String type) {
		return "axe".equals(type) || "battleaxe".equals(type) || "hatchet".equals(type);
	}

	/**
	 * R196 {@code xj.isEffectiveAgainstBlock:139-150}：工具类型有效 **且** 材质等级 ≥ 方块最低等级。
	 * 有效性 = 现代 {@code mineable} 标签族 ∪ R196 显式方块集合；剑/刀/匕首按 {@link #isSwordEffective}（显式集）。
	 * <p><b>砂岩台阶提前特例（{@code xj:140-149}）</b>：对 {@code BlockSlab} 且 {@code getModelBlock(metadata)==aqz.V} 且
	 * {@code this instanceof ya}（斧/战斧）→ **直接 true，位于常规材质/等级门之前**（绕过等级门）。见 {@link #isSandstoneSingleSlab}。
	 */
	public static boolean isEffective(Tool tool, BlockState state) {
		if (tool == null) {
			return false;
		}

		// canonical xj.isEffectiveAgainstBlock:140-149 —— 斧/战斧对砂岩**单层**台阶提前有效，早于等级门。
		if (isAxeFamily(tool.type()) && isSandstoneSingleSlab(state)) {
			return true;
		}

		// aqs:6-9材质akc.A/clay、硬度0：xj材料匹配允许铲/鹤嘴锄、镐、战锤、斧/战斧；仍须满足采掘等级门。
		if (isMonsterEgg(state)) {
			return (isShovelFamily(tool.type()) || "pickaxe".equals(tool.type())
					|| "warhammer".equals(tool.type()) || isAxeFamily(tool.type()))
					&& tool.material().level() >= MiteBlockLevels.minLevel(state);
		}

		boolean inSet;

		if (isSwordFamily(tool.type())) {
			inSet = isSwordEffective(state);
		} else {
			TagKey<Block> tag = mineableTag(tool.type());
			inSet = ((tag != null && state.is(tag)) && !r196TagExcluded(tool, state)) || r196ExtraBlock(tool, state);
		}

		if (!inSet) {
			return false;
		}

		return tool.material().level() >= MiteBlockLevels.minLevel(state);
	}

	/**
	 * R196 砂岩**单层**台阶的现代等价：{@code BlockSlabGroup1} 子类型 1（{@code aqz.ap}，{@code aqz:83}，材质
	 * {@code akc.stone}，{@code getModelBlock==aqz.V} 见 {@code BlockSlabGroup1:37-43}），现代 {@code SANDSTONE_SLAB}
	 * 且 {@code SlabType != DOUBLE}（bottom/top）。
	 * <p>R196 元数据 bit 8 = 上半（{@code BlockSlab.isBottom/isTop:57-63}；{@code getMetadataNotes:50-52}）→ 现代 bottom/top；
	 * R196 **双层是独立方块** {@code BlockDoubleSlab}（{@code aqz.ao}，{@code aqz:84}，**非** {@code BlockSlab}）→ 现代
	 * {@code SlabType.DOUBLE} **不**套特例；斧对它走常规路径（{@code akc.stone} 不在斧材质、{@code ao} 不在斧显式集）。
	 * <b>限定</b>：此「双层斧无效」仅指**当前默认标签/集合**——自定义数据包若把 sandstone_slab 加入现代 axe 标签，
	 * 标签 OR 仍可通过，代码不阻止该路径。
	 * <p><b>未映射（本轮未证）</b>：{@code CUT_SANDSTONE_SLAB}/{@code SMOOTH_SANDSTONE_SLAB} **本轮未证**其 R196 对应 →
	 * **不**加入；**不得**由未映射推定 R196 不存在其它砂岩外观变体。
	 * <p>R196 砂岩台阶 {@code getMinHarvestLevel==1}（{@code BlockSlab:113-116}；双层委托 {@code BlockDoubleSlab:111-112}）——
	 * 本项目 {@link MiteBlockLevels} 已登记 {@code minecraft:sandstone_slab}=1（S1-058），各状态（bottom/top/double）生效。
	 */
	/**
	 * A-08：现代 mineable 标签中**不属于** R196 该工具材质/方块集的成员（逐材质核对 r196_block_props.tsv）。
	 * 镐/战锤 yn.java:4-27 无 akc.G(piston, id29/33/34)、akc.g(anvil, amv)、akc.p(sand: 砂岩熔炉 220/221)；
	 * 斧 ya.java:4-5 无 akc.l(vine, id106)、akc.k(plants: cocoa id127)、akc.q(circuits: 按钮 id77/143)。
	 */
	private static boolean r196TagExcluded(Tool tool, BlockState state) {
		return switch (tool.type()) {
			case "pickaxe", "warhammer" -> state.is(Blocks.PISTON) || state.is(Blocks.STICKY_PISTON)
					|| state.is(Blocks.PISTON_HEAD) || state.is(Blocks.MOVING_PISTON)
					|| state.is(BlockTags.ANVIL) || isR196FurnaceOf(state, "sandstone");
			case "axe", "battleaxe", "hatchet" -> state.is(Blocks.VINE) || state.is(Blocks.COCOA)
					|| state.is(BlockTags.BUTTONS);
			default -> false;
		};
	}

	/** A-08：R196 aqz.V(id24, aqh) 含子类型 0..3 = 普通/雕纹/平滑/神圣（aqh:45-54）；端口 port_to_r196_ids.tsv 把
	 * sandstone/chiseled_sandstone/cut_sandstone/mite:sacred_sandstone 均映射 id24 ⇒ ya 的 aqz.V 特例（ya:5,15,30）同适用。 */
	private static boolean isR196SandstoneV(BlockState state) {
		if (state.is(Blocks.SANDSTONE) || state.is(Blocks.CHISELED_SANDSTONE) || state.is(Blocks.CUT_SANDSTONE)) {
			return true;
		}
		Identifier key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return key != null && "mite".equals(key.getNamespace()) && "sacred_sandstone".equals(key.getPath());
	}

	/** A-08：R196 akc.k(plants) 的 MITE 专有方块：BlockOnion 234、BlockCropsDead/CarrotDead/PotatoDead/OnionDead 235-238、
	 * BlockBush 249（r196_block_props.tsv）⇒ zl.java:4 / yx.java / ItemKnife.java:20 的 akc.k 均覆盖。 */
	private static boolean isR196MitePlant(BlockState state) {
		Block b = state.getBlock();
		if (b == MiteBlocks.ONIONS || b == MiteBlocks.ONIONS_DEAD || b == MiteBlocks.WHEAT_DEAD
				|| b == MiteBlocks.CARROTS_DEAD || b == MiteBlocks.POTATOES_DEAD) {
			return true;
		}
		Identifier key = BuiltInRegistries.BLOCK.getKey(b);
		return key != null && "mite".equals(key.getNamespace()) && "blueberry_bush".equals(key.getPath());
	}

	private static boolean isSandstoneSingleSlab(BlockState state) {
		return state.getBlock() == Blocks.SANDSTONE_SLAB
				&& state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE;
	}

	/** R196 剑/刀/匕首同族（{@code zl}；{@code ItemDagger extends zl}；{@code ItemKnife extends ItemDagger}）；基础效率均 2.0。 */
	private static boolean isSwordFamily(String type) {
		return "sword".equals(type) || "dagger".equals(type) || "knife".equals(type);
	}

	/** R196 铲族（{@code ItemShovel}；{@code ItemMattock extends ItemShovel}——「锄本身就是铲类」）。 */
	private static boolean isShovelFamily(String type) {
		return "shovel".equals(type) || "mattock".equals(type);
	}

	/**
	 * R196 {@code aqs}（monster egg，id97，{@code aqs:7}材质 {@code akc.A}=clay，工具集合见{@code isEffective}）的现代等价：原版 {@code InfestedBlock}
	 * （{@code infested_stone}/{@code infested_cobblestone}/{@code infested_stone_bricks} 等）
	 * + 端口 {@code mite:infested_netherrack}（R196 metadata 3）。
	 */
	private static boolean isMonsterEgg(BlockState state) {
		return state.getBlock() instanceof InfestedBlock || state.is(MiteBlocks.INFESTED_NETHERRACK);
	}

	/**
	 * R196 {@code zl.java:4} 剑/刀/匕首有效材质：{@code akc.r}(carpet)、{@code n}(cloth)、{@code tree_leaves}、
	 * {@code k}(plants → dandelion / flowers / reeds(sugar_cane) / cocoa / hay_block)、{@code B}(pumpkin)、
	 * {@code l}(vine → tallgrass)、{@code F}(web)。映射为现代标签/方块：
	 * carpet→{@code #wool_carpets}、cloth→{@code #wool}、tree_leaves→{@code #leaves}、vine→藤蔓与 tallgrass 方块、
	 * pumpkin→pumpkin/jack_o_lantern/carved_pumpkin、web→cobweb、plants 中的 sugar_cane/cocoa/hay_block 显式。
	 * <p><b>近似</b>：花以 {@code #minecraft:flowers} ∪ 端口 {@code mite:flower_*} 近似（R196 "dahlia" 无明确现代对应）——列未完成。
	 */
	private static boolean isSwordEffective(BlockState state) {
		return state.is(BlockTags.LEAVES)
				|| state.is(BlockTags.WOOL)
				|| state.is(BlockTags.WOOL_CARPETS)
				|| state.is(BlockTags.BEDS)
				|| state.is(BlockTags.FLOWERS)
				|| MiteBlocks.isR196Flower(state)
				|| state.is(BlockTags.SAPLINGS)
				|| state.is(BlockTags.CROPS)
				|| state.is(Blocks.BROWN_MUSHROOM)
				|| state.is(Blocks.RED_MUSHROOM)
				|| state.is(Blocks.LILY_PAD)
				|| state.is(Blocks.NETHER_WART)
				|| state.is(Blocks.PUMPKIN_STEM)
				|| state.is(Blocks.MELON_STEM)
				|| state.is(Blocks.ATTACHED_PUMPKIN_STEM)
				|| state.is(Blocks.ATTACHED_MELON_STEM)
				|| state.is(Blocks.SUGAR_CANE)
				|| state.is(Blocks.COCOA)
				|| state.is(Blocks.HAY_BLOCK)
				|| isPumpkinMaterial(state)
				|| state.is(Blocks.VINE)
				|| state.is(Blocks.CAVE_VINES)
				|| state.is(Blocks.CAVE_VINES_PLANT)
				|| state.is(Blocks.WEEPING_VINES)
				|| state.is(Blocks.WEEPING_VINES_PLANT)
				|| state.is(Blocks.TWISTING_VINES)
				|| state.is(Blocks.TWISTING_VINES_PLANT)
				|| state.is(Blocks.SHORT_GRASS)
				|| state.is(Blocks.FERN)
				|| state.is(Blocks.DEAD_BUSH)
				|| state.is(MiteBlocks.WITHERWOOD)
				|| isR196MitePlant(state) // A-08: zl.java:4 akc.k 含 MITE 洋葱/枯作物/灌木
				|| state.is(Blocks.COBWEB);
	}

	/**
	 * R196 {@code xj.getStrVsBlock:152-155}（工具层）：有效方块 = {@code 4.0 × 材质效率 × 类型倍率}；
	 * 否则回退 {@code yc.getStrVsBlock:628-630} = 0.0。
	 * 斧/战斧（战斧继承 {@code ya}）对 {@code aqz.V}（sandstone，{@code aqz.java:58}）额外 ×0.5（{@code ya.java:14-15}）。
	 */
	public static float miningSpeed(Tool tool, BlockState state) {
		if (!isEffective(tool, state)) {
			return 0.0F;
		}

		float multiplier = typeMultiplier(tool.type());

		if (isAxeFamily(tool.type()) && isR196SandstoneV(state)) { // A-08: aqz.V 全子类型 (ya:15)
			multiplier *= 0.5F;
		}

		return BASE_EFFICIENCY * tool.material().efficiency() * multiplier;
	}

	/**
	 * R196 {@code xj.getBaseHarvestEfficiency(block)}（工具层基础效率，**未乘**材质效率；用于
	 * {@code ReferenceFileWriter.writeToolHarvestEfficiencyFiles:1175-1223}）：{@code 4.0 × 类型倍率}，
	 * 斧/战斧（{@code ya}族）对 {@code aqz.V}（sandstone）再 ×0.5（{@code ya:14-15}）。
	 * 与 {@link #miningSpeed} 的倍率部分一致（后者再乘 {@code tool.material().efficiency()}）。
	 */
	public static float baseHarvestEfficiency(Tool tool, BlockState state) {
		float multiplier = typeMultiplier(tool.type());

		if (isAxeFamily(tool.type()) && isR196SandstoneV(state)) { // A-08: aqz.V 全子类型 (ya:15)
			multiplier *= 0.5F;
		}

		return BASE_EFFICIENCY * multiplier;
	}

	/**
	 * R196 {@code akc.requiresTool:340-342} = {@code requires_tool || getMinHarvestLevel(metadata) > 0}。
	 * 用于玩家层徒手回退（{@code uf.getCurrentPlayerStrVsBlock:887-893}）与 digger（{@code EntityAnimalWatcher:196}）。
	 * {@code requires_tool} 以现代 {@code BlockState.requiresCorrectToolForDrops()} 近似（**共享材质位映射为近似，未逐材质等价**）；
	 * 最低等级 &gt; 0 覆盖基岩 100、石砖 2 等（见 {@link MiteBlockLevels}）。
	 */
	public static boolean requiresTool(BlockState state) {
		// R196 akc.requiresTool:340-342 的主判 = min_harvest_level > 0（O-129 / 02-01 切回）。
		if (MiteBlockLevels.minLevel(state) > 0) {
			return true;
		}

		// Canonical akc:47,63-66,72,102: these materials have neither .f() nor a positive level.
		// An amv anvil uses akc.g, not its crafting metal; aqs subtypes all use clay.
		if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.COBWEB)
				|| state.is(Blocks.COAL_BLOCK) || state.is(Blocks.ANVIL)
				|| state.is(Blocks.CHIPPED_ANVIL) || state.is(Blocks.DAMAGED_ANVIL)
				|| state.getBlock() instanceof MiteAnvilBlock
				|| state.is(MiteBlocks.INFESTED_NETHERRACK) || state.is(MiteBlocks.INFESTED_COPPERSPINE)) {
			return false;
		}
		// Preserve host behavior only for blocks without a confirmed canonical override.
		return state.requiresCorrectToolForDrops();
	}

	/**
	 * R196 各工具 {@code getBaseDecayRateForBreakingBlock}（耐久消耗速率，非速度）：
	 * <ul>
	 *   <li>镐 {@code yn:48-50} = 1.0；锹 {@code ItemShovel:27-29} = 0.5；锄 {@code yb:34-36} = 2.0；</li>
	 *   <li>斧 {@code ya:29-31}：{@code block==aqz.V}(sandstone) ? 1.875 : 1.0；</li>
	 *   <li>战斧 {@code ItemBattleAxe:28-30} = 斧速率 × 1.25；战锤 {@code ItemWarHammer:24-26} = 镐速率 × 2/3；</li>
	 *   <li>镰刀 {@code ItemScythe:24-26}：{@code block==aqz.ac}(tallgrass) 或 {@code aqz.aE}(wheat) ? 0.5 : 2.0；</li>
	 *   <li>剑、匕首各方块速率 2.0；小刀对植物/藤/布材质方块 0.5、其它方块 1.0（{@code zl:29-31}、{@code ItemKnife:19-23}）。</li>
	 *   <li>木/燧石等其它材质速率同类型一致（仅材质等级/效率不同）。</li>
	 */
	public static float blockDecayRate(Tool tool, BlockState state) {
		return switch (tool.type()) {
			case "pickaxe" -> 1.0F;
			case "shovel" -> 0.5F;
			case "mattock" -> 0.5F * 0.8F; // ItemMattock.getBaseDecayRateForBreakingBlock:26-29
			case "hoe" -> 2.0F;
			case "axe" -> isR196SandstoneV(state) ? 1.875F : 1.0F; // A-08: ya:30 aqz.V 全子类型
			case "hatchet" -> (isR196SandstoneV(state) ? 1.875F : 1.0F) * 4.0F / 3.0F;
			case "battleaxe" -> (isR196SandstoneV(state) ? 1.875F : 1.0F) * 1.25F;
			case "warhammer" -> 1.0F * 2.0F / 3.0F;
			case "scythe" -> SCYTHE_BLOCKS.contains(state.getBlock()) ? 0.5F : 2.0F;
			// zl/ItemDagger：{@code zl.java:29-31}=2.0；ItemKnife {@code ItemKnife.java:19-23}：材质 n/k/l ? 2.0/4 : 2.0/2。
			case "sword", "dagger" -> 2.0F;
			case "knife" -> isKnifePlantMaterial(state) ? 0.5F : 1.0F;
			// canonical ItemCudgel:35-38 getBaseDecayRateForBreakingBlock = 0.25F；ItemClub 无覆写 ⇒ 同值。
			case "cudgel", "club" -> 0.25F;
			default -> 1.0F;
		};
	}

	/** R196 {@code ItemKnife.java:20} 判定材质为 {@code akc.n}(cloth：wool/床)/{@code k}(plants：花/树苗/蘑菇/睡莲/地狱疣/作物/茎/reeds/cocoa/hay)/{@code l}(vine：tallgrass/藤蔓) 的方块集（现代近似；不含 {@code B}=西瓜）。 */
	private static boolean isKnifePlantMaterial(BlockState state) {
		return state.is(BlockTags.WOOL)
				|| state.is(BlockTags.BEDS)
				|| state.is(BlockTags.FLOWERS)
				|| MiteBlocks.isR196Flower(state)
				|| state.is(BlockTags.SAPLINGS)
				|| state.is(BlockTags.CROPS)
				|| state.is(Blocks.BROWN_MUSHROOM)
				|| state.is(Blocks.RED_MUSHROOM)
				|| state.is(Blocks.LILY_PAD)
				|| state.is(Blocks.NETHER_WART)
				|| state.is(Blocks.PUMPKIN_STEM)
				|| state.is(Blocks.MELON_STEM)
				|| state.is(Blocks.ATTACHED_PUMPKIN_STEM)
				|| state.is(Blocks.ATTACHED_MELON_STEM)
				|| state.is(Blocks.SUGAR_CANE)
				|| state.is(Blocks.COCOA)
				|| state.is(Blocks.HAY_BLOCK)
				|| state.is(Blocks.SHORT_GRASS)
				|| state.is(Blocks.FERN)
				|| state.is(Blocks.DEAD_BUSH)
				|| state.is(MiteBlocks.WITHERWOOD)
				|| state.is(Blocks.VINE)
				|| state.is(Blocks.CAVE_VINES)
				|| state.is(Blocks.CAVE_VINES_PLANT)
				|| state.is(Blocks.WEEPING_VINES)
				|| state.is(Blocks.WEEPING_VINES_PLANT)
				|| state.is(Blocks.TWISTING_VINES)
				|| state.is(Blocks.TWISTING_VINES_PLANT)
				|| isR196MitePlant(state); // A-08: ItemKnife.java:20 akc.k
	}

	/**
	 * R196 {@code xj.getToolDecayFromBreakingBlock:161-169}：
	 * {@code hardness==0 → 0}；否则 {@code decay = 100 × rate}；
	 * {@code return max(max((int)(hardness×decay), (int)(decay/20)), 1)}（原运算顺序与 float→int 截断）。
	 */
	public static int blockDecayAmount(Tool tool, BlockState state, float hardness) {
		if (hardness == 0.0F) {
			return 0;
		}

		float decay = 100.0F * blockDecayRate(tool, state);
		return Math.max(Math.max((int) (hardness * decay), (int) (decay / 20.0F)), 1);
	}

	/**
	 * R196 各工具 {@code getBaseDecayRateForAttackingEntity}（攻击耐久消耗速率）：
	 * 镐 {@code yn:52-55}=1.0；斧 {@code ya:33-36}=1.0；锹 {@code ItemShovel:31-34}=1.0；锄 {@code yb:38-41}=2.0；
	 * 战斧 {@code ItemBattleAxe:32-35}=1.0×0.75；战锤 {@code ItemWarHammer:28-31}=1.0×2/3；
	 * 镰刀 {@code ItemScythe:28-35} 的默认倍率为 4.0；附魔分支由 {@link #attackDecayAmount(Tool, ItemStack)} 处理；
	 * 剑、匕首、小刀均为 0.5（{@code xj.getBaseDecayRateForAttackingEntity} 对应覆写）。
	 */
	public static float attackDecayRate(Tool tool) {
		return switch (tool.type()) {
			case "pickaxe", "axe", "shovel" -> 1.0F;
			case "mattock" -> 1.0F; // ItemMattock extends ItemShovel
			case "hatchet" -> 1.0F * 4.0F / 3.0F;
			case "hoe", "shears" -> 2.0F; // yb:38-41, yx:39-42
			case "battleaxe" -> 1.0F * 0.75F;
			case "warhammer" -> 1.0F * 2.0F / 3.0F;
			case "scythe" -> 4.0F;
			case "sword", "dagger", "knife" -> 0.5F;
			// canonical ItemCudgel:40-42 getBaseDecayRateForAttackingEntity = 0.25F；ItemClub 无覆写 ⇒ 同值。
			case "cudgel", "club" -> 0.25F;
			default -> 1.0F;
		};
	}

	/** R196 {@code xj.getToolDecayFromAttackingEntity:171-173}：{@code max((int)(100 × rate), 1)}。 */
	public static int attackDecayAmount(Tool tool) {
		return Math.max((int) (100.0F * attackDecayRate(tool)), 1);
	}

	/**
	 * R196 {@code xj.getBaseDecayRateForBreakingBlock(null)}（**general factor**，无方块特例）：
	 * 复刻 {@link #blockDecayRate} 在「非砂岩（斧族）/非镰刀目标/非刀具植物材质」下的取值。
	 * 用于 {@code ReferenceFileWriter.writeToolDecayRateFiles:1151}。
	 */
	public static float baseBlockDecayRate(Tool tool) {
		return switch (tool.type()) {
			case "pickaxe" -> 1.0F;
			case "shovel" -> 0.5F;
			case "mattock" -> 0.5F * 0.8F;
			case "hoe" -> 2.0F;
			case "axe" -> 1.0F;
			case "hatchet" -> 1.0F * 4.0F / 3.0F;
			case "battleaxe" -> 1.0F * 1.25F;
			case "warhammer" -> 1.0F * 2.0F / 3.0F;
			case "scythe" -> 2.0F;
			case "sword", "dagger" -> 2.0F;
			case "knife" -> 1.0F;
			// canonical ItemCudgel:35-38（getBaseDecayRateForBreakingBlock = 0.25F，与方块无关）；ItemClub 无覆写。
			case "cudgel", "club" -> 0.25F;
			default -> 1.0F;
		};
	}

	/**
	 * R196 镰刀攻击耐久（{@code ItemScythe:28-35}）：{@code vampiric → 1.0}、{@code aau.l}(=锋利 id16) {@code → 2.0}、
	 * 否则 {@code 4.0}；经 {@code xj.getToolDecayFromAttackingEntity:171-173} 换算为 {@code max((int)(100×rate),1)}。
	 * 其余工具同 {@link #attackDecayAmount(Tool)}。
	 */
	public static int attackDecayAmount(Tool tool, ItemStack stack) {
		if (tool != null && "scythe".equals(tool.type())) {
			if (MiteEnchantments.itemLevel(stack, "mite:vampiric") > 0) {
				return 100;
			}

			if (MiteEnchantments.itemLevel(stack, "minecraft:sharpness") > 0) {
				return 200;
			}

			return 400;
		}

		return attackDecayAmount(tool);
	}
}
