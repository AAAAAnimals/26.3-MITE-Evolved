package com.mite.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 方块溶解周期（{@code aqz.getDissolvePeriod(metadata, nb):2481-2549}）。
 *
 * <p>返回**tick** 数：{@code 0} = 立即溶解、{@code >0} = 逐段溶解、{@code -1} = 不溶解。
 *
 * <pre>
 * pepsin 分支（:2482-2493）：
 *   if (this == bZ) return 400;                       // bZ = tripWire（aqz:171，id 132 = arl, akc.q）
 *   if (this.cU.isHarmedByPepsin()) {                 // akc:130 默认 false，仅显式 set 者为 true
 *      if (this.cU != akc.n && != akc.r && != akc.E) return 0;
 *      return 400;                                    // cloth / carpet / cake
 *   }
 *
 * acid 分支（:2494-2545）：
 *   if (this instanceof anz||ank||amx||aqy||aph) return this.cU.isHarmedByAcid() ? 400 : -1;
 *   if (this instanceof amv) return ((amv)this).getMetalType().isHarmedByAcid() ? 400 : -1;   // 铁砧
 *   if (this instanceof amy||arr||apb||aqj||aoy||anb||ast||asu||ang||apg||apy||aqf||ari||aoc
 *       || this==cl || this instanceof anp || this==cs || this instanceof aot || this==cB) return 400;
 *   if (this.cU.isHarmedByAcid()) {                   // akc:131 默认 true；setLiquid/setRockyMineral/
 *      if (this instanceof aqr || this instanceof aqb) return -1;      // setMetal(false)/setHarmedByAcid(false) 置 false
 *      if (this instanceof aoh||aog||anj || this==bU) return 400;
 *      if (this instanceof aro||aoz || this.cU==akc.n || this.cU==akc.E) return 0;
 *      if (!this.isSolid(metadata)) { if (this == bY) return 400; return 0; }
 *   }
 *   return -1;
 * </pre>
 *
 * <p><b>材质层（canonical → 端口）</b>：{@code akc} 默认 {@code is_harmed_by_acid = true}，仅
 * {@code setLiquid} / {@code setRockyMineral} / {@code setMetal(false)} / {@code setHarmedByAcid(false)}
 * 置 false（雪冰、玻璃、矿石/石类、非酸蚀金属、液体）。端口无材质模型，故：
 * <ul>
 *   <li>{@code aph}（金属方块）与 {@code aqy}（金属栏杆）与 {@code amv}（铁砧）三组按**金属名**判定
 *       {@code setMetal(true|null)}：iron/copper/silver/ancient_metal 为酸蚀材质（400），
 *       gold/mithril/adamantium 为非酸蚀（−1）；玻璃板 {@code aqy(102, akc.s)} 为非酸蚀（−1）。</li>
 *   <li>材质末端分支里「酸蚀且非实心」的方块 = R196 {@code BlockPlant}（plants）/藤蔓（vine）/
 *       火把红石火把（circuits，{@code BlockMounted}）/蜘蛛网（web）等；端口按现代标签/方块显式列出。</li>
 *   <li>矿石/石类/液体/雪冰等非酸蚀且现代无对应溶解语义者不列出（自然落 -1）。</li>
 * </ul>
 */
public final class MiteBlockDissolve {
	private MiteBlockDissolve() {
	}

	/** {@code setMetal(true)} 的 R196 材质：酸蚀。 */
	// (removed 2026-10-16, GM roll14 acid-arrow work order) the acid-harmed metal list now lives in
	// MiteMaterialProperties, the single source of truth shared with the item/arrow side.
	/** R196 金属方块（{@code aph}）的金属名集合（{@code aqz:81,82,97,133,204-207,252}）。 */
	private static final java.util.Set<String> METAL_BLOCKS =
			java.util.Set.of("iron", "gold", "diamond", "emerald", "copper", "silver", "mithril",
					"adamantium", "ancient_metal");

	/** R196 {@code aqz.getDissolvePeriod(metadata, nb.pepsin)}。 */
	public static int pepsinPeriod(BlockState state) {
		if (state.is(Blocks.TRIPWIRE)) {
			return 400; // aqz.bZ
		}

		if (state.is(Blocks.COBWEB)) {
			return 0; // aqz.ab = arp(akc.F)；akd("web").setHarmedByPepsin()，材质非 cloth/carpet/cake → 0
		}

		if (state.is(BlockTags.WOOL) || state.is(BlockTags.WOOL_CARPETS) || state.is(Blocks.CAKE)) {
			return 400; // akc.n(cloth) / akc.r(carpet) / akc.E(cake)
		}

		// 其它 pepsin 材质方块（leather/肉/汤/蛋等）在现代无对应方块 → 无 0 分支命中项。
		return -1;
	}

	/**
	 * R196 {@code aqz.getDissolvePeriod(metadata, nb.acid)}（{@code :2494-2545}）。
	 *
	 * <p>显式 400 组依赖 R196 方块类（{@code anz} 门、{@code ank} 木箱、{@code amx}、{@code aqy} 金属栏杆、
	 * {@code aph} 金属块、{@code amv} 铁砧）与固定类表（石按钮/拉杆/告示牌/梯子/床/活塞族/仙人掌/西瓜/南瓜/
	 * 中继器/活板门/附魔台/比较器/漏斗/栅栏/栅栏门/炼药锅/铁轨族/头颅/阳光探测器/干草块/可可豆/绊线钩）。
	 */
	public static int acidPeriod(BlockState state) {
		// —— canonical :2495-2497 / :2499-2501：材质门控类组 ——
		if (state.is(BlockTags.DOORS)) {
			return 400; // anz（木门/铁门材质均酸蚀）
		}

		if (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST)) {
			return 400; // ank（木箱 akc.d wood → 酸蚀）
		}

		if (state.getBlock() instanceof MiteAnvilBlock || state.is(BlockTags.ANVIL)) {
			return acidHarmedMetal(state) ? 400 : -1; // amv：getMetalType().isHarmedByAcid()
		}

		if (isMetalBars(state)) {
			return acidHarmedMetal(state) ? 400 : -1; // aqy（金属栏杆，材质酸蚀）
		}

		if (state.is(Blocks.GLASS_PANE)) {
			return -1; // aqz.bv = aqy(102, akc.s)；玻璃材质 setRockyMineral(true) → 非酸蚀
		}

		if (isMetalBlock(state)) {
			return acidHarmedMetal(state) ? 400 : -1; // aph（金属方块，逐金属材质）
		}

		// —— canonical :2503-2523：固定 400 类表 ——
		if (state.is(BlockTags.STONE_BUTTONS) || state.is(Blocks.LEVER) || state.is(BlockTags.ALL_SIGNS)
				|| state.is(BlockTags.CEILING_HANGING_SIGNS) || state.is(BlockTags.WALL_HANGING_SIGNS)
				|| state.is(Blocks.LADDER) || state.is(BlockTags.BEDS)
				|| state.is(Blocks.PISTON) || state.is(Blocks.STICKY_PISTON) || state.is(Blocks.PISTON_HEAD)
				|| state.is(Blocks.CACTUS) || state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)
				|| state.is(Blocks.JACK_O_LANTERN) || state.is(Blocks.REPEATER) || state.is(BlockTags.TRAPDOORS)
				|| state.is(Blocks.ENCHANTING_TABLE) || state.is(Blocks.COMPARATOR) || state.is(Blocks.HOPPER)
				|| state.is(BlockTags.FENCES) || state.is(BlockTags.FENCE_GATES) || state.is(Blocks.CAULDRON)
				|| state.is(Blocks.WATER_CAULDRON) || state.is(Blocks.LAVA_CAULDRON)
				|| state.is(Blocks.POWDER_SNOW_CAULDRON) || state.is(BlockTags.RAILS)
				|| state.is(Blocks.IRON_BARS)
				|| state.is(BlockTags.DOORS) || state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST)
				// O-025（2026-10-16）：原版三种铁砧已被 `mite/remove_blocks.txt:27-29` 注销 ⇒ 其 `state.is(Blocks.ANVIL/…)`
				// 恒为假（死条件）；改按本文件同一 R196 判据（`:95`）以自有件 `MiteAnvilBlock` 表述。
				|| state.getBlock() instanceof MiteAnvilBlock
				|| state.is(BlockTags.SKULLS) || state.is(Blocks.DAYLIGHT_DETECTOR) || state.is(Blocks.HAY_BLOCK)
				|| state.is(Blocks.COCOA) || state.is(Blocks.TRIPWIRE_HOOK)) {
			return 400;
		}

		// —— canonical :2525-2545：材质末端分支 ——
		if (state.is(Blocks.REDSTONE_WIRE) || state.is(BlockTags.WOODEN_BUTTONS)) {
			return -1; // aqb 红石粉 / aqr 木按钮：材质酸蚀但类判定 -1
		}

		// —— 0 组（瞬时溶解）——
		if (state.is(Blocks.LILY_PAD) || state.is(BlockTags.LEAVES) || state.is(BlockTags.WOOL)
				|| state.is(BlockTags.WOOL_CARPETS) || state.is(Blocks.CAKE)) {
			return 0;
		}

		if (isAcidHarmedNonSolid(state)) {
			return 0; // 酸蚀材质 + !isSolid(metadata)（且非 bY）
		}

		return -1;
	}

	/**
	 * canonical {@code aqz.onContactWithPepsin:2432-2450}：`period = getDissolvePeriod(pepsin)`；`<0` ⇒ false；
	 * 服务端 `period == 0 || show_fx` ⇒ `blockFX(steam)`（由 {@link #blockFx} 逐条复刻，见其登记）；`period == 0` ⇒
	 * `world.i(x,y,z)`（setBlockToAir）→ true；否则 false。
	 */
	public static boolean onContactWithPepsin(net.minecraft.server.level.ServerLevel level,
			net.minecraft.core.BlockPos pos, net.minecraft.core.Direction face, boolean showFx) {
		int period = pepsinPeriod(level.getBlockState(pos));

		if (period < 0) {
			return false;
		}

		if (period == 0 || showFx) {
			blockFx(level, pos, BlockEffect.STEAM); // aqz:2441 world.blockFX(EnumBlockFX.steam, x, y, z)
		}

		if (period == 0) {
			level.removeBlock(pos, false);
			return true;
		}

		return false;
	}

	/**
	 * canonical {@code aqz.onContactWithAcid:2452-2479}：`period = getDissolvePeriod(acid)`；`<0` ⇒ false；
	 * 服务端 `period == 0 || show_fx` ⇒ `blockFX(period == 0 ? smoke_and_steam : steam)`（由 {@link #blockFx} 逐条复刻）；
	 * `period == 0` ⇒ setBlockToAir → true。
	 * 草/菌丝特例（{@code :2469-2475}）：顶面或 null 面先置泥土，再无条件发 smoke_and_steam。
	 */
	public static boolean onContactWithAcid(net.minecraft.server.level.ServerLevel level,
			net.minecraft.core.BlockPos pos, net.minecraft.core.Direction face, boolean showFx) {
		BlockState contacted = level.getBlockState(pos);
		if (contacted.is(Blocks.GRASS_BLOCK) || contacted.is(Blocks.MYCELIUM)) {
			if (face == null || face == net.minecraft.core.Direction.UP) {
				level.setBlock(pos, Blocks.DIRT.defaultBlockState(), 3);
				blockFx(level, pos, BlockEffect.SMOKE_AND_STEAM); // aqz:2471-2472, independent of showFx
				return true;
			}
			return false;
		}
		int period = acidPeriod(contacted);

		if (period < 0) {
			return false;
		}

		if (period == 0 || showFx) {
			// aqz:2459 world.blockFX(period == 0 ? smoke_and_steam : steam, x, y, z)
			blockFx(level, pos, period == 0 ? BlockEffect.SMOKE_AND_STEAM : BlockEffect.STEAM);
		}

		if (period == 0) {
			level.removeBlock(pos, false);
			return true;
		}

		return false;
	}

	/** {@code aqy}：金属栏杆（{@code minecraft:iron_bars} / {@code copper_bars} / mite 金属栏杆）。 */
	private static boolean isMetalBars(BlockState state) {
		String path = registryPath(state);
		return path != null && path.endsWith("_bars");
	}

	/** {@code aph}：R196 九种金属方块；现代同名方块（{@code iron_block} 等）。 */
	private static boolean isMetalBlock(BlockState state) {
		String path = registryPath(state);
		if (path == null || !path.endsWith("_block")) {
			return false;
		}

		return METAL_BLOCKS.contains(path.substring(0, path.length() - "_block".length()));
	}

	/**
	 * {@code akc.is_harmed_by_acid()}：默认 true，仅 {@code setMetal(false)} 的金属为 false。
	 * 由方块注册名（金属前缀）判定（{@code aqz:81-257} 的金属方块/栏杆/铁砧实例）。
	 */
	private static boolean acidHarmedMetal(BlockState state) {
		String path = registryPath(state);

		if (path == null) {
			return false;
		}

		String metal = path;

		for (String suffix : new String[] {"_block", "_bars", "_anvil"}) {
			if (metal.endsWith(suffix)) {
				metal = metal.substring(0, metal.length() - suffix.length());
				break;
			}
		}

		// canonical 原版铁砧（{@code aqz.cm = amv(145, akc.f)}）注册名无 "_anvil" 后缀。
		if (metal.equals("anvil") || metal.startsWith("chipped") || metal.startsWith("damaged")) {
			metal = "iron";
		}

		// 2026-10-16 (GM roll14 acid-arrow work order): shared single source of truth -- the block side and the
		// item/arrow side both consult MiteMaterialProperties.isHarmedByAcid, so the two tables cannot drift apart.
		return MiteMaterialProperties.isHarmedByAcid(metal);
	}

	/**
	 * 材质末端分支的「酸蚀且非实心」集合（→ 0）。对应 R196 {@code BlockPlant}(plants)、藤蔓(vine)、
	 * 火把/红石火把(circuits, {@code BlockMounted})、甘蔗(reeds, plants)、绊线(arl, circuits)、蜘蛛网(web)、
	 * 草/蕨/枯死灌木/蘑菇（plants）等；不含玻璃/雪冰/液体等非酸蚀材质。
	 */
	private static boolean isAcidHarmedNonSolid(BlockState state) {
		if (state.is(BlockTags.SAPLINGS) || state.is(BlockTags.FLOWERS)
				|| MiteBlocks.isR196Flower(state)
				|| state.is(BlockTags.CROPS) || state.is(Blocks.SUGAR_CANE) || state.is(Blocks.VINE)
				|| state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT) || state.is(Blocks.TRIPWIRE)
				|| state.is(Blocks.COBWEB) || state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)
				|| state.is(Blocks.REDSTONE_TORCH) || state.is(Blocks.REDSTONE_WALL_TORCH)
				|| state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.DEAD_BUSH)
				|| state.is(Blocks.TALL_GRASS) || state.is(Blocks.LARGE_FERN)
				|| state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.RED_MUSHROOM)) {
			return true;
		}

		return false;
	}

	private static String registryPath(BlockState state) {
		net.minecraft.resources.Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return id == null ? null : id.getPath();
	}

	/**
	 * canonical {@code EnumBlockFX}（定义见 {@code EnumBlockFX.java:1}，客户端投递见 {@code bcw.java:1677-1745}）。
	 * 只建模溶解链实际用到的三态：
	 *
	 * <ul>
	 *   <li>{@code steam}（{@code bcw:1693-1700}）：8× {@code explode} + {@code random.fizz}(0.5,
	 *       2.6+(r-r)*0.8)；</li>
	 *   <li>{@code smoke_and_steam}（{@code bcw:1701-1710}）：6× {@code largesmoke} + 6× {@code explode} + 同一 fizz；</li>
	 *   <li>{@code steam_particles_only}（{@code bcw:1693-1698}）：8× {@code explode}，<b>不</b>播音。</li>
	 * </ul>
	 */
	public enum BlockEffect {
		STEAM,
		SMOKE_AND_STEAM,
		STEAM_PARTICLES_ONLY
	}

	/**
	 * canonical {@code abw.blockFX:5907-5922} 的客户端投递（{@code bcw.java:1693-1710}）。
	 *
	 * <p>具体粒子/音效逐行实现见 {@link MiteBlockFX}：canonical 客户端在方块内做**有界均匀**采样
	 * （{@code x + Math.random()}），fizz 走 {@code random.fizz}（{@link MiteSounds#RANDOM_FIZZ}）。
	 */
	public static void blockFx(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
			BlockEffect kind) {
		switch (kind) {
			case SMOKE_AND_STEAM -> MiteBlockFX.smokeAndSteam(level, pos);
			case STEAM -> MiteBlockFX.steam(level, pos);
			case STEAM_PARTICLES_ONLY -> MiteBlockFX.steamParticlesOnly(level, pos);
		}
	}

	/**
	 * canonical {@code aqz.doRenderBoundsIntersectWith(world, x, y, z, entity.E)}：用方块的<b>渲染包围盒</b>
	 * （不是碰撞形状）与该实体 AABB 判交。
	 *
	 * <p>26.3 的等价物是 {@code BlockStateBase.getVisualShape(BlockGetter, BlockPos, CollisionContext)}
	 * （{@code BlockBehaviour.java:696}，{@code ClipContext.VISUAL} 用的就是它）；原实现取的是碰撞形状
	 * {@code getShape}，对火把/栏杆/雪层/睡莲等「渲染盒 ≠ 碰撞盒」的方块会漏判或多判。
	 */
	public static boolean renderBoundsIntersect(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
			net.minecraft.world.phys.AABB box) {
		var shape = level.getBlockState(pos).getShape(level, pos,
				net.minecraft.world.phys.shapes.CollisionContext.empty());
		return !shape.isEmpty() && shape.bounds().move(pos).intersects(box);
	}

	/** canonical {@code arg}：火把 aqz.av 与红石火把 aqz.aU/aV（{@code apn extends arg}）。 */
	public static boolean isTorch(BlockState state) {
		return state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)
				|| state.is(Blocks.REDSTONE_TORCH) || state.is(Blocks.REDSTONE_WALL_TORCH);
	}

	/** canonical {@code IBlockWithPartner.getPartner(world,x,y,z)}：门/床/双格植物的另一半。 */
	private static net.minecraft.core.BlockPos partnerPos(BlockState state, net.minecraft.core.BlockPos pos) {
		if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)) {
			return state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)
					== net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER ? pos.above() : pos.below();
		}
		if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART)
				&& state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
			net.minecraft.core.Direction facing = state.getValue(
					net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
			return state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART)
					== net.minecraft.world.level.block.state.properties.BedPart.HEAD
							? pos.relative(facing.getOpposite()) : pos.relative(facing);
		}
		return null;
	}

	/**
	 * canonical {@code abw.destroyBlockWithoutDroppingItem:1230-1258}：
	 * <pre>
	 * if (block instanceof IBlockWithPartner) {
	 *    BlockWithPartner p = ((IBlockWithPartner)block).getPartner(world, x, y, z);
	 *    if (p != null) { this.blockFX(p.x, p.y, p.z, fx); this.i(p.x, p.y, p.z); }   // :1244-1246
	 * }
	 * this.blockFX(x, y, z, fx);                                                      // :1252
	 * return this.i(x, y, z);                                                         // :1253
	 * </pre>
	 * 而 {@code i(x,y,z) == f(x,y,z,0,0,3)}（{@code abw:1182-1184}）：flags=3 静默置空 —— 无掉落、无破坏粒子、
	 * 无 {@code BLOCK_DESTROY} 事件（与 26.3 {@code Level.destroyBlock(pos,false)} 的差异正在于此）。
	 */
	public static void destroyWithoutDropping(net.minecraft.server.level.ServerLevel level,
			net.minecraft.core.BlockPos pos, BlockEffect fx) {
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) return;
		net.minecraft.core.BlockPos partner = partnerPos(state, pos);
		if (partner != null && level.getBlockState(partner).is(state.getBlock())) {
			blockFx(level, partner, fx);
			// Remove both halves before neighbor notifications; otherwise the surviving half
			// runs the host's ordinary unsupported-door drop path in between these writes.
			level.setBlock(partner, Blocks.AIR.defaultBlockState(), 18);
		}
		blockFx(level, pos, fx);
		// UPDATE_KNOWN_SHAPE also suppresses shape-driven drops between the two writes.
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), partner == null ? 2 : 18);
		if (partner != null) level.updateNeighborsAt(partner, state.getBlock());
		level.updateNeighborsAt(pos, state.getBlock());
	}

	/**
	 * 接触回调分派：canonical 有两条**互不相同**的实现，按方块类型分流。
	 *
	 * <ul>
	 *   <li>{@code tl.onCollidedWithBlock:165-203}（岩浆怪）：{@code arg}(火把族) 有掉落销毁；可燃介质无掉落
	 *       销毁 + {@code smoke_and_steam}；冰冷方块融化后无条件自伤 1.0F（{@code nb.absolute}）。</li>
	 *   <li>{@code EntityGelatinousCube.onCollidedWithBlock:147-168}（凝胶族）：{@code arg} 无掉落销毁 +
	 *       {@code smoke_and_steam} + 自伤 1.0F（{@code nb.a} = {@code inFire}，**不是** absolute）；
	 *       {@code dissolvesBlockInstantly}（period==0）无掉落销毁；{@code anr} 作物置枯萎。</li>
	 * </ul>
	 *
	 * <p>Per-cell phase ordering remains tracked by F-0403/F-0406.
	 */
	public static void onBlockContact(net.minecraft.world.entity.monster.cubemob.AbstractCubeMob cube,
			net.minecraft.core.BlockPos pos) {
		if (!(cube.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
		BlockState state = level.getBlockState(pos);
		if (!renderBoundsIntersect(level, pos, cube.getBoundingBox())) return;
		boolean magma = cube instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube;
		// arg == BlockMounted：火把 aqz.av（arg:50）与红石火把 aqz.aU/aV（apn extends arg）。
		if (isTorch(state)) {
			if (magma) {
				// tl:173-175 destroyBlock(new BlockBreakInfo(...).setCollidedWith(this), true) —— **有掉落**
				level.destroyBlock(pos, true, cube);
			} else {
				// EntityGelatinousCube:150-153 —— 无掉落 + smoke_and_steam + 自伤 1.0F（nb.a = inFire）
				destroyWithoutDropping(level, pos, BlockEffect.SMOKE_AND_STEAM);
				cube.hurtServer(level, level.damageSources().inFire(), 1.0F);
			}
			return;
		}
		if (!magma) {
			// EntityGelatinousCube:156-164：先 dissolvesBlockInstantly，再作物枯萎。
			boolean acidic = MiteCubeAi.isAcidic(cube);
			if ((acidic ? acidPeriod(state) : pepsinPeriod(state)) == 0) {
				destroyWithoutDropping(level, pos, acidic ? BlockEffect.SMOKE_AND_STEAM : BlockEffect.STEAM);
				return;
			}
			if (state.hasProperty(MiteCropState.BLIGHTED)) {
				level.setBlock(pos, state.setValue(MiteCropState.BLIGHTED, true), 2);
			}
			return;
		}
		// Only proven canonical plant/vine carriers; modern-only plant tags are deliberately excluded.
		if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.DEAD_BUSH)
				|| state.is(Blocks.OAK_SAPLING) || state.is(Blocks.SPRUCE_SAPLING)
				|| state.is(Blocks.BIRCH_SAPLING) || state.is(Blocks.JUNGLE_SAPLING)
				|| MiteBlocks.isR196Flower(state) || state.is(Blocks.BROWN_MUSHROOM)
				|| state.is(Blocks.RED_MUSHROOM) || state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS)
				|| state.is(Blocks.POTATOES) || state.getBlock() instanceof MiteOnionBlock
				|| state.is(Blocks.PUMPKIN_STEM) || state.is(Blocks.MELON_STEM)
				|| state.is(Blocks.ATTACHED_PUMPKIN_STEM) || state.is(Blocks.ATTACHED_MELON_STEM)
				|| state.is(Blocks.COCOA) || state.is(Blocks.NETHER_WART) || state.is(Blocks.VINE)) {
			// tl:179 destroyBlockWithoutDroppingItem(..., EnumBlockFX.smoke_and_steam)
			destroyWithoutDropping(level, pos, BlockEffect.SMOKE_AND_STEAM);
			return;
		}
		// 与 MiteFireSpread.melt 同源（同一 abw.tryToMeltBlock:6340-6342 语义，两份实现并存），
		// 裁决见 reviews/offline-fix-20261026/COORD-20261027/integration-notes.md 的 I-008。
		if (state.is(Blocks.ICE) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SNOW)) {
			// abw.tryToMeltBlock:6340-6342 calls melt directly (no climate/canMelt gate).
			if (state.is(Blocks.ICE)) {
				level.setBlock(pos, Blocks.WATER.defaultBlockState().setValue(
						net.minecraft.world.level.block.LiquidBlock.LEVEL, 1), 3);
			} else if (state.is(Blocks.SNOW_BLOCK)) {
				level.setBlock(pos, Blocks.SNOW.defaultBlockState().setValue(
						net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 7), 3);
			} else {
				int layers = state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS);
				level.setBlock(pos, layers == 1 ? Blocks.AIR.defaultBlockState()
						: state.setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, layers - 1), 3);
			}
			// tl:184-186：tryToMeltBlock 成功才 blockFX(steam)，与 hurt 分开（tl:188 无条件）
			blockFx(level, pos, BlockEffect.STEAM);
			// tl:188 is unconditional even when the world rejects the melt write.
			cube.hurtServer(level, MiteDamageSources.absolute(level), 1.0F);
			return;
		}
	}

	/** Canonical EntityGelatinousCube:9-18,170-300; block/dimension/xyz/progress, 64 active slots. */
	public static final class Progress {
		public int[] active = new int[384];
		public final java.util.List<int[]> extended = new java.util.ArrayList<>();

		private int index(int id, int dim, net.minecraft.core.BlockPos pos) {
			for (int i = 0; i < 64; i++) {
				int b = i * 6;
				if (active[b] == id && active[b + 1] == dim && active[b + 2] == pos.getX()
						&& active[b + 3] == pos.getY() && active[b + 4] == pos.getZ()) return i;
			}
			return -1;
		}
		private void store(int b) {
			for (int[] info : extended) {
				boolean matches = true;
				for (int i = 0; i < 5; i++) if (info[i] != active[b + i]) { matches = false; break; }
				if (matches) { info[5] = active[b + 5]; return; }
			}
			extended.add(java.util.Arrays.copyOfRange(active, b, b + 6));
		}
		private int extendedProgress(int id, int dim, net.minecraft.core.BlockPos pos) {
			for (int[] info : extended) if (info[0] == id && info[1] == dim && info[2] == pos.getX()
					&& info[3] == pos.getY() && info[4] == pos.getZ()) return info[5];
			return 0;
		}
		private int add(int id, int dim, net.minecraft.core.BlockPos pos, int value) {
			for (int i = 0; i < 64; i++) if (active[i * 6] == 0) {
				int b = i * 6;
				active[b] = id; active[b + 1] = dim; active[b + 2] = pos.getX();
				active[b + 3] = pos.getY(); active[b + 4] = pos.getZ(); active[b + 5] = value;
				return i;
			}
			throw new IllegalStateException("setDissolvingBlock: wasn't able to add another block");
		}
	}

	/** nn.getBlocksOccupied:3060-3093: .01F expansion and x/z/y scan order. */
	private static java.util.List<net.minecraft.core.BlockPos> occupied(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.Mob self) {
		var box = self.getBoundingBox().inflate((double) 0.01F);
		var result = new java.util.ArrayList<net.minecraft.core.BlockPos>();
		for (int x = net.minecraft.util.Mth.floor(box.minX); x <= net.minecraft.util.Mth.floor(box.maxX); x++) {
			for (int z = net.minecraft.util.Mth.floor(box.minZ); z <= net.minecraft.util.Mth.floor(box.maxZ); z++) {
				for (int y = net.minecraft.util.Mth.floor(box.minY); y <= net.minecraft.util.Mth.floor(box.maxY); y++) {
					var pos = new net.minecraft.core.BlockPos(x, y, z);
					var state = level.getBlockState(pos);
					if (!state.isAir() && net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(
							state.getShape(level, pos).move(x, y, z), net.minecraft.world.phys.shapes.Shapes.create(box),
							net.minecraft.world.phys.shapes.BooleanOp.AND)) result.add(pos);
				}
			}
		}
		return result;
	}

	/** EntityGelatinousCube.c:329-379: only periodic progress; no per-tick countdown reset. */
	public static boolean dissolveTick(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.Mob self, int size, boolean acidic, Progress progress) {
		int dim = MiteRunegate.dimensionId(level);
		var infos = occupied(level, self);
		progress.extended.removeIf(info -> info[1] != dim
				|| !(self.distanceToSqr(info[2] + 0.5D, info[3] + 0.5D, info[4] + 0.5D) < 256.0D)
				|| BuiltInRegistries.BLOCK.getId(level.getBlockState(new net.minecraft.core.BlockPos(info[2], info[3], info[4])).getBlock()) != info[0]);
		for (int i = 0; i < 64; i++) {
			int b = i * 6;
			if (progress.active[b] == 0) continue;
			boolean found = false;
			for (var pos : infos) if (progress.index(BuiltInRegistries.BLOCK.getId(level.getBlockState(pos).getBlock()), dim, pos) == i) {
				found = true; break;
			}
			if (!found) { progress.store(b); progress.active[b] = 0; }
		}
		boolean feeding = false;
		for (var pos : infos) {
			var state = level.getBlockState(pos);
			int id = BuiltInRegistries.BLOCK.getId(state.getBlock());
			int period = acidic ? acidPeriod(state) : pepsinPeriod(state);
			if (period < 20) continue;
			int index = progress.index(id, dim, pos);
			if (index < 0) index = progress.add(id, dim, pos, progress.extendedProgress(id, dim, pos));
			int b = index * 6;
			progress.active[b + 5] += size;
			if (progress.active[b + 5] >= period / 20) {
				// EntityGelatinousCube:368 destroyBlockWithoutDroppingItem(..., acidic ? smoke_and_steam : steam)
				destroyWithoutDropping(level, pos, acidic ? BlockEffect.SMOKE_AND_STEAM : BlockEffect.STEAM);
				progress.active[b] = 0;
			} else {
				feeding = true;
				// EntityGelatinousCube:371 blockFX(steam_particles_only)：只粒子、无声
				blockFx(level, pos, BlockEffect.STEAM_PARTICLES_ONLY);
			}
		}
		return feeding;
	}

	/**
	 * EntityGelatinousCube.bl:119-145: instant/crop branch runs each AI tick, before super.bl.
	 *
	 * <pre>
	 * for (BlockInfo info : getBlocksOccupiedWithStandardExpansion()) {                    // :121-124
	 *    int dissolve_period = getDissolvePeriod(info.block, x, y, z);                      // :127
	 *    if (dissolve_period != 0 &amp;&amp; !(info.block instanceof arg) &amp;&amp; !(info.block instanceof anr)) {
	 *       if (dissolve_period > 0) { setBlockFeedingCountdown(20); break; }              // :131-133
	 *    } else if (isBlockSolid(x, y, z)) {
	 *       destroyBlockWithoutDroppingItem(x, y, z, acidic ? smoke_and_steam : steam);    // :137
	 *    } else {
	 *       onCollidedWithBlock(info.block, x, y, z);                                      // :139
	 *    }
	 * }
	 * </pre>
	 *
	 * {@code onCollidedWithBlock:147-168} 先要求 {@code doRenderBoundsIntersectWith}（非实心分支才走这里），
	 * 再依次：{@code arg}(火把族) → 无掉落销毁 + {@code smoke_and_steam} + 自伤 1.0F({@code nb.a=inFire}) 并
	 * <b>返回</b>；{@code dissolvesBlockInstantly}(period==0) → 无掉落销毁；{@code anr}(作物) → 置枯萎。
	 */
	public static boolean dissolveInstant(net.minecraft.server.level.ServerLevel level,
			net.minecraft.world.entity.Mob self, boolean acidic) {
		for (var pos : occupied(level, self)) {
			var state = level.getBlockState(pos);
			if (state.isAir()) continue;
			int period = acidic ? acidPeriod(state) : pepsinPeriod(state);
			boolean crop = state.is(BlockTags.CROPS);
			boolean torch = isTorch(state);
			if (period != 0 && !torch && !crop) {
				// :131-133 —— 只对「需要逐段溶解」的普通方块触发进食倒计时
				if (period > 0) return true;
				continue;
			}
			if (MiteBlockSolidity.isSolid(state)) {
				// :137 destroyBlockWithoutDroppingItem(..., acidic ? smoke_and_steam : steam)
				destroyWithoutDropping(level, pos, acidic ? BlockEffect.SMOKE_AND_STEAM : BlockEffect.STEAM);
				continue;
			}
			// :149 doRenderBoundsIntersectWith —— 非实心方块必须真的与实体盒子相交
			if (!renderBoundsIntersect(level, pos, self.getBoundingBox())) continue;
			if (torch) {
				// :150-153 —— arg：无掉落销毁 + smoke_and_steam + 自伤 1.0F(inFire)；canonical 只 return
				// onCollidedWithBlock，bl 的循环继续扫下一格，故此处 continue。
				destroyWithoutDropping(level, pos, BlockEffect.SMOKE_AND_STEAM);
				self.hurtServer(level, level.damageSources().inFire(), 1.0F);
				continue;
			}
			if (period == 0) {
				// :156-159 dissolvesBlockInstantly → 无掉落销毁（FX 按酸性）
				destroyWithoutDropping(level, pos, acidic ? BlockEffect.SMOKE_AND_STEAM : BlockEffect.STEAM);
			} else if (state.hasProperty(MiteCropState.BLIGHTED)) {
				// :160-163 anr → setBlighted(true)
				level.setBlock(pos, state.setValue(MiteCropState.BLIGHTED, true), 2);
			}
		}
		return false;
	}

	/** R196 {@code EntityGelatinousCube.getDissolvePeriod} 的进程序列化（{@code Map} → int 流：x,y,z,progress）。 */
	public static int[] serialize(java.util.Map<net.minecraft.core.BlockPos, Integer> progress) {
		int[] flat = new int[progress.size() * 4];
		int index = 0;

		for (java.util.Map.Entry<net.minecraft.core.BlockPos, Integer> entry : progress.entrySet()) {
			flat[index++] = entry.getKey().getX();
			flat[index++] = entry.getKey().getY();
			flat[index++] = entry.getKey().getZ();
			flat[index++] = entry.getValue();
		}

		return flat;
	}

	public static void deserialize(int[] flat, java.util.Map<net.minecraft.core.BlockPos, Integer> progress) {
		progress.clear();

		for (int i = 0; i + 3 < flat.length; i += 4) {
			progress.put(new net.minecraft.core.BlockPos(flat[i], flat[i + 1], flat[i + 2]), flat[i + 3]);
		}
	}
}
