package com.mite.content;

/**
 * R196 射线策略（canonical {@code RaycastPolicies.java:1-339}）——工单 #40 步骤 ①（策略模型 + 预设）。
 *
 * <p>常量（{@code :2-8}）：{@code TERMINATE=-1}、{@code IGNORE=0}、{@code IMPEDE_BY_10=1}、
 * {@code IMPEDE_BY_50=5}、{@code IMPEDE_BY_90=9}、{@code TERMINATE_10_PERCENT=11}、{@code TERMINATE_50_PERCENT=15}。
 *
 * <p>逐材质字段（默认 {@code -1}）：liquids / glass_and_ice / all_portals / open_portals / open_gates /
 * tall_grass / leaves / reeds / vines / fence / metal_bars / non_solid_block / **uncovered_cauldron**。
 *
 * <p>预设赋值（逐字提取自 canonical）：见各 {@code for*} 方法。
 *
 * <p><b>登记（未做，最小续接点）</b>：① {@code setForBluntProjectile(entity, raycast)} 的 {@code raycast.setOriginator(entity)}
 * 待 `MiteRaycast` 落地后接入；② 「方块 → 材质 → 策略」查表（{@code RaycastPolicies} 其余部分）与 `MiteRaycast`（DDA/阻抗）
 * 未落；③ 消费点（选择/攻击/视觉/物理伸手/投掷物/第三人称）替换未落。
 */
public final class MiteRaycastPolicies {
	public static final int TERMINATE = -1;
	public static final int IGNORE = 0;
	public static final int IMPEDE_BY_10 = 1;
	public static final int IMPEDE_BY_50 = 5;
	public static final int IMPEDE_BY_90 = 9;
	public static final int TERMINATE_10_PERCENT = 11;
	public static final int TERMINATE_50_PERCENT = 15;

	private int liquidsPolicy = -1;
	private int glassAndIcePolicy = -1;
	private int allPortalsPolicy = -1;
	private int openPortalsPolicy = -1;
	/** SF-0071：`forThirdPersonView` 建档时的第三人称标志（canonical `RaycastPolicies.setForThirdPersonView`）。 */
	private boolean thirdPersonView;
	private int openGatesPolicy = -1;
	private int tallGrassPolicy = -1;
	private int leavesPolicy = -1;
	private int reedsPolicy = -1;
	private int vinesPolicy = -1;
	private int fencePolicy = -1;
	private int metalBarsPolicy = -1;
	private int nonSolidBlockPolicy = -1;
	private int uncoveredCauldronPolicy = -1;

	private boolean immutable;

	public MiteRaycastPolicies setLiquidsPolicy(int policy) {
		this.liquidsPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setGlassAndIcePolicy(int policy) {
		this.glassAndIcePolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setAllPortalsPolicy(int policy) {
		this.allPortalsPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setOpenPortalsPolicy(int policy) {
		this.openPortalsPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setOpenGatesPolicy(int policy) {
		this.openGatesPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setTallGrassPolicy(int policy) {
		this.tallGrassPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setLeavesPolicy(int policy) {
		this.leavesPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setReedsPolicy(int policy) {
		this.reedsPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setVinesPolicy(int policy) {
		this.vinesPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setFencePolicy(int policy) {
		this.fencePolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setMetalBarsPolicy(int policy) {
		this.metalBarsPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setNonSolidBlockPolicy(int policy) {
		this.nonSolidBlockPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setUncoveredCauldronPolicy(int policy) {
		this.uncoveredCauldronPolicy = policy;
		return this;
	}

	public MiteRaycastPolicies setImmutable() {
		this.immutable = true;
		return this;
	}

	public boolean isImmutable() {
		return this.immutable;
	}

	public int liquidsPolicy() {
		return this.liquidsPolicy;
	}

	public int glassAndIcePolicy() {
		return this.glassAndIcePolicy;
	}

	public int allPortalsPolicy() {
		return this.allPortalsPolicy;
	}

	public int openPortalsPolicy() {
		return this.openPortalsPolicy;
	}

	public int openGatesPolicy() {
		return this.openGatesPolicy;
	}

	public int tallGrassPolicy() {
		return this.tallGrassPolicy;
	}

	public int leavesPolicy() {
		return this.leavesPolicy;
	}

	public int reedsPolicy() {
		return this.reedsPolicy;
	}

	public int vinesPolicy() {
		return this.vinesPolicy;
	}

	public int fencePolicy() {
		return this.fencePolicy;
	}

	public int metalBarsPolicy() {
		return this.metalBarsPolicy;
	}

	public int nonSolidBlockPolicy() {
		return this.nonSolidBlockPolicy;
	}

	public int uncoveredCauldronPolicy() {
		return this.uncoveredCauldronPolicy;
	}

	private boolean multipleEntities;
	private boolean includeNonCollidableEntities;

	/** canonical {@code alwaysIgnoreLiquids:...}。 */
	public boolean alwaysIgnoreLiquids() {
		return this.liquidsPolicy == 0;
	}

	/** canonical {@code getMutableCopy():...}（逐字段复制，含 14 策略 + 2 布尔；返回可变副本）。 */
	public MiteRaycastPolicies getMutableCopy() {
		MiteRaycastPolicies copy = new MiteRaycastPolicies();
		copy.liquidsPolicy = this.liquidsPolicy;
		copy.glassAndIcePolicy = this.glassAndIcePolicy;
		copy.allPortalsPolicy = this.allPortalsPolicy;
		copy.openPortalsPolicy = this.openPortalsPolicy;
		copy.thirdPersonView = this.thirdPersonView;
		copy.openGatesPolicy = this.openGatesPolicy;
		copy.tallGrassPolicy = this.tallGrassPolicy;
		copy.leavesPolicy = this.leavesPolicy;
		copy.reedsPolicy = this.reedsPolicy;
		copy.vinesPolicy = this.vinesPolicy;
		copy.fencePolicy = this.fencePolicy;
		copy.metalBarsPolicy = this.metalBarsPolicy;
		copy.nonSolidBlockPolicy = this.nonSolidBlockPolicy;
		copy.uncoveredCauldronPolicy = this.uncoveredCauldronPolicy;
		copy.multipleEntities = this.multipleEntities;
		copy.includeNonCollidableEntities = this.includeNonCollidableEntities;
		return copy;
	}

	/** canonical {@code setMultipleEntities:...}。 */
	public MiteRaycastPolicies setMultipleEntities(boolean value) {
		if (this.immutable) {
			return this;
		}

		this.multipleEntities = value;
		return this;
	}

	/** canonical {@code setIncludeNonCollidableEntities:...}。 */
	public MiteRaycastPolicies setIncludeNonCollidableEntities(boolean value) {
		if (this.immutable) {
			return this;
		}

		this.includeNonCollidableEntities = value;
		return this;
	}

	public boolean getMultipleEntities() {
		return this.multipleEntities;
	}

	public boolean getNonCollidableEntityPolicy() {
		return this.includeNonCollidableEntities;
	}

	/**
	 * R196 {@code ignoreBlock(block, world, x, y, z, raycast):...}——「方块→材质→策略」查表。
	 * 端口以现代方块状态 + {@code fullyImpeded}(策略值) 谓词表达（谓词语义由 `MiteRaycast` 提供）。
	 *
	 * <p><b>登记（近似）</b>：R196 按方块**类/材质**判定（{@code akc.s}glass/{@code akc.w}ice/{@code aoz}树叶/
	 * {@code aqe}甘蔗/{@code arm}藤/{@code aoh}栏杆/{@code aqy}金属栏杆/{@code aqz.ac·aj·ai}高草花/{@code anr}作物/
	 * {@code aqz.bL·cv}炼药锅）；端口以现代方块/标签近似；{@code arp}（未定位）与「开放门/开放传送门」判定沿用近似。
	 */
	public boolean ignoreBlock(net.minecraft.world.level.block.state.BlockState state,
			net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
			java.util.function.IntPredicate fullyImpeded, boolean thirdPersonView) {
		net.minecraft.world.level.block.Block block = state.getBlock();
		boolean glass = block == net.minecraft.world.level.block.Blocks.GLASS
				|| block == net.minecraft.world.level.block.Blocks.GLASS_PANE
				|| block == net.minecraft.world.level.block.Blocks.GLOWSTONE;
		boolean ice = block == net.minecraft.world.level.block.Blocks.ICE
				|| block == net.minecraft.world.level.block.Blocks.PACKED_ICE;

		if (this.glassAndIcePolicy != -1 && (glass || ice) && !fullyImpeded.test(this.glassAndIcePolicy)) {
			return !thirdPersonView || !ice;
		}

		// SF-0079（canonical `RaycastPolicies.java:335-345` 的 `isPortal` 分支 + `anz.java:556-569` 等门类覆写）：
		// R196 的 “portal” 类别除三种维度门户块外，还含**门 / 活板门 / 栅栏门**，且不看开闭状态。
		if (isR196Portal(state)) {
			if (this.allPortalsPolicy != -1 && !fullyImpeded.test(this.allPortalsPolicy)) {
				return true;
			}
		}

		// SF-0081（canonical `aqz.java:64,459,1084-1089`）：蜘蛛网属 tallGrass 策略集合，视线每块累加 50 阻抗
		// （两块即满 100 → 不再忽略并按默认单位箱命中）。
		if (this.tallGrassPolicy != -1
				&& (state.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS)
						|| state.is(net.minecraft.world.level.block.Blocks.FERN)
						|| state.is(net.minecraft.world.level.block.Blocks.COBWEB)
						|| MiteBlocks.isR196Flower(state)
						|| block instanceof net.minecraft.world.level.block.CropBlock)
				&& !fullyImpeded.test(this.tallGrassPolicy)) {
			return true;
		}

		// canonical RaycastPolicies:353-356：`!block.is_always_solid && (block.is_never_solid || !block.isSolid(world.h(x,y,z))
		// || block.getCollisionBoundsCombined(world,x,y,z,null,true) == null)`。
		// 端口：「合并碰撞边界为空」以 `state.getCollisionShape(level,pos).isEmpty()` 表达（**世界+坐标参与**，不再是 state-only 近似）。
		if (this.nonSolidBlockPolicy != -1
				&& !MiteBlockSolidity.isAlwaysSolid(state)
				&& (MiteBlockSolidity.isNeverSolid(state)
						|| !MiteBlockSolidity.isSolid(state)
						|| state.getCollisionShape(level, pos).isEmpty())
				&& !fullyImpeded.test(this.nonSolidBlockPolicy)) {
			return true;
		}

		// SF-0075（canonical `RaycastPolicies.java:358-362`）：uncovered_cauldron 集合 = 原版**锅**（`aqz.bL = anj(118)`）
		// 与**漏斗**（`aqz.cv = aot(154)`），并且仅当**上方方块底面不是平面实心**（`!isBlockFaceFlatAndSolid(x,y+1,z,BOTTOM)`）
		// 时才被忽略——即被盖住的锅/漏斗不算“未覆盖”。
		if (this.uncoveredCauldronPolicy != -1
				&& (state.getBlock() instanceof net.minecraft.world.level.block.AbstractCauldronBlock
						|| state.getBlock() instanceof net.minecraft.world.level.block.HopperBlock)
				&& !level.getBlockState(pos.above()).isFaceSturdy(level, pos.above(), net.minecraft.core.Direction.DOWN)
				&& !fullyImpeded.test(this.uncoveredCauldronPolicy)) {
			return true;
		}

		if (this.leavesPolicy != -1 && state.is(net.minecraft.tags.BlockTags.LEAVES)
				&& !fullyImpeded.test(this.leavesPolicy)) {
			return true;
		}

		if (this.reedsPolicy != -1 && state.is(net.minecraft.world.level.block.Blocks.SUGAR_CANE)
				&& !fullyImpeded.test(this.reedsPolicy)) {
			return true;
		}

		if (this.vinesPolicy != -1 && state.is(net.minecraft.world.level.block.Blocks.VINE)
				&& !fullyImpeded.test(this.vinesPolicy)) {
			return true;
		}

		if (this.fencePolicy != -1 && state.is(net.minecraft.tags.BlockTags.FENCES)
				&& !fullyImpeded.test(this.fencePolicy)) {
			return true;
		}

		// SF-0082（canonical `RaycastPolicies` 的 metal bars 分支按 `aqy` 类判定）：R196 金属栏杆除原版
		// `aqz.bu`(101 iron_bars) 外还有 6 种 MITE 金属栏杆（`fenceCopper/Silver/Gold/Mithril/Adamantium/AncientMetal`，
		// `aqz.java:214,231-238`），端口注册在 `mite:<metal>_fence`（`MiteBlocks.java:577-584`，同为 IronBarsBlock）。
		// 玻璃板 `aqz.bv`(102) 也是 `aqy` 但由 glassAndIce 分支单独处理，故此处必须排除 StainedGlassPaneBlock。
		return this.metalBarsPolicy != -1 && isR196MetalBars(state) && !fullyImpeded.test(this.metalBarsPolicy);
	}

	/**
	 * R196 “portal” 类别（canonical `RaycastPolicies.java:205-221,267-281,335-345` + `anz.java:556-569`）：
	 * 三种维度门户块 + 门 / 活板门 / 栅栏门（该类不看 open 状态，`isPortal` 恒真）。
	 */
	private static boolean isR196Portal(net.minecraft.world.level.block.state.BlockState state) {
		if (state.is(net.minecraft.world.level.block.Blocks.NETHER_PORTAL)
				|| state.is(net.minecraft.world.level.block.Blocks.END_PORTAL)
				|| state.is(net.minecraft.world.level.block.Blocks.END_GATEWAY)) {
			return true;
		}

		net.minecraft.world.level.block.Block block = state.getBlock();
		return block instanceof net.minecraft.world.level.block.DoorBlock
				|| block instanceof net.minecraft.world.level.block.TrapDoorBlock
				|| block instanceof net.minecraft.world.level.block.FenceGateBlock;
	}

	/**
	 * R196 `aqy` 金属栏杆（`aqz.java:140,214,231-238`）：原版 iron_bars + 6 种 MITE 金属栏杆。
	 * 端口把 MITE 栏杆注册为 `mite:<metal>_fence` 的 {@code IronBarsBlock}（`MiteBlocks.java:577-584`）。
	 */
	private static boolean isR196MetalBars(net.minecraft.world.level.block.state.BlockState state) {
		if (state.is(net.minecraft.world.level.block.Blocks.IRON_BARS)) {
			return true;
		}

		if (!(state.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock)
				|| state.getBlock() instanceof net.minecraft.world.level.block.StainedGlassPaneBlock) {
			return false;
		}

		net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return id != null && "mite".equals(id.getNamespace()) && id.getPath().endsWith("_fence");
	}

	/** canonical {@code setForVision:...}。 */
	public MiteRaycastPolicies forVision() {
		if (this.immutable) {
			return this;
		}

		this.setLiquidsPolicy(0);
		this.setGlassAndIcePolicy(0);
		this.setAllPortalsPolicy(0);
		this.setTallGrassPolicy(5);
		this.setLeavesPolicy(5);
		this.setReedsPolicy(5);
		this.setVinesPolicy(5);
		this.setFencePolicy(0);
		this.setMetalBarsPolicy(0);
		return this;
	}

	/** canonical {@code setForPhysicalReach:...}。 */
	public MiteRaycastPolicies forPhysicalReach() {
		if (this.immutable) {
			return this;
		}

		this.setLiquidsPolicy(0);
		this.setOpenGatesPolicy(0);
		this.setTallGrassPolicy(0);
		this.setReedsPolicy(0);
		this.setVinesPolicy(0);
		this.setNonSolidBlockPolicy(0);
		this.setUncoveredCauldronPolicy(0);
		return this;
	}

	/** canonical {@code setForBluntProjectile(entity, raycast):...}（{@code raycast.setOriginator(entity)} 待 `MiteRaycast`）。 */
	public MiteRaycastPolicies forBluntProjectile() {
		if (this.immutable) {
			return this;
		}

		this.setLiquidsPolicy(0);
		this.setOpenGatesPolicy(0);
		this.setTallGrassPolicy(0);
		this.setVinesPolicy(15);
		return this;
	}

	/** canonical {@code setForPiercingProjectile:...}（= blunt + leaves 11 / reeds 0 / vines 0 / metal_bars 0）。 */
	public MiteRaycastPolicies forPiercingProjectile() {
		this.forBluntProjectile();

		if (this.immutable) {
			return this;
		}

		this.setLeavesPolicy(11);
		this.setReedsPolicy(0);
		this.setVinesPolicy(0);
		this.setMetalBarsPolicy(0);
		return this;
	}

	/** canonical {@code setForThirdPersonView:...}。 */
	public MiteRaycastPolicies forThirdPersonView() {
		if (this.immutable) {
			return this;
		}

		this.setLiquidsPolicy(0);
		this.setGlassAndIcePolicy(0);
		this.setAllPortalsPolicy(0);
		this.setTallGrassPolicy(0);
		this.setReedsPolicy(5);
		this.setVinesPolicy(0);
		this.setFencePolicy(0);
		this.setMetalBarsPolicy(0);
		this.thirdPersonView = true;
		return this;
	}

	/** SF-0071：本策略集是否第三人称相机用（`forThirdPersonView`）。 */
	public boolean isThirdPersonView() {
		return this.thirdPersonView;
	}

	/** canonical {@code RaycastPolicies.for_selection_hit_liquids}（全默认 -1）。 */
	public static final MiteRaycastPolicies FOR_SELECTION_HIT_LIQUIDS = new MiteRaycastPolicies().setImmutable();

	/** canonical {@code for_selection_ignore_liquids}。 */
	public static final MiteRaycastPolicies FOR_SELECTION_IGNORE_LIQUIDS =
			new MiteRaycastPolicies().setLiquidsPolicy(IGNORE).setImmutable();

	/** canonical {@code for_vision_standard}。 */
	public static final MiteRaycastPolicies FOR_VISION_STANDARD =
			new MiteRaycastPolicies().forVision().setImmutable();

	/** canonical {@code for_vision_ignore_leaves}。 */
	public static final MiteRaycastPolicies FOR_VISION_IGNORE_LEAVES =
			new MiteRaycastPolicies().forVision().setLeavesPolicy(0).setImmutable();

	/** canonical {@code for_physical_reach}。 */
	public static final MiteRaycastPolicies FOR_PHYSICAL_REACH =
			new MiteRaycastPolicies().forPhysicalReach().setImmutable();

	/** canonical {@code for_physical_reach_narrow}。 */
	public static final MiteRaycastPolicies FOR_PHYSICAL_REACH_NARROW =
			new MiteRaycastPolicies().forPhysicalReach().setMetalBarsPolicy(0).setImmutable();

	/** canonical {@code for_entity_item_pickup}。 */
	public static final MiteRaycastPolicies FOR_ENTITY_ITEM_PICKUP =
			new MiteRaycastPolicies().forPhysicalReach().setLeavesPolicy(0).setImmutable();

	/** canonical {@code for_blunt_projectile}。 */
	public static final MiteRaycastPolicies FOR_BLUNT_PROJECTILE =
			new MiteRaycastPolicies().forBluntProjectile().setImmutable();

	/** canonical {@code for_piercing_projectile}。 */
	public static final MiteRaycastPolicies FOR_PIERCING_PROJECTILE =
			new MiteRaycastPolicies().forPiercingProjectile().setImmutable();

	/** canonical {@code for_third_person_view}。 */
	public static final MiteRaycastPolicies FOR_THIRD_PERSON_VIEW =
			new MiteRaycastPolicies().forThirdPersonView().setImmutable();

	/** canonical {@code RaycastPolicies.for_selection(boolean hit_liquids)}。 */
	public static MiteRaycastPolicies forSelection(boolean hitLiquids) {
		return hitLiquids ? FOR_SELECTION_HIT_LIQUIDS : FOR_SELECTION_IGNORE_LIQUIDS;
	}

	/** canonical {@code RaycastPolicies.for_vision(boolean ignore_leaves)}。 */
	public static MiteRaycastPolicies forVision(boolean ignoreLeaves) {
		return ignoreLeaves ? FOR_VISION_IGNORE_LEAVES : FOR_VISION_STANDARD;
	}
}
