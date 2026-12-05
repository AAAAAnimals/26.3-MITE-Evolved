package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;

/**
 * canonical 导航器 {@code rf}（{@code reference/MITE-R196-verified-src/rf.java:1-350}）的现代适配器：
 * 把 R196 的**四个显式寻路标志**逐位建模，并复刻 {@code getPathToXYZ} 的入口门与 {@code alg} 的游泳入口。
 *
 * <pre>
 * rf.java:11  public boolean j = true;   → canPassOpenWoodenDoors()       （脚本文档中记为 j）
 * rf.java:12  public boolean k;          → canPathThroughClosedWoodenDoors()（k）
 * rf.java:13  public boolean l;          → avoidsWater()                  （l）
 * rf.java:14  public boolean m;          → canEntitySwim()                （m）
 * rf.java:22-24 a(boolean) → l ; :26-28 a() → l ; :30-32 b(boolean) → k ; :34-36 c(boolean) → j ;
 * rf.java:38-40 c() → k ; :50-52 e(boolean) → m
 * rf.java:62-64 getPathToXYZ(x,y,z,max) = !l() ? null : world.a(entity,x,y,z,max,j,k,l,m)
 * rf.java:204-206 l() = entity.F || (m && (entity.H() || entity.J()))  —— F=onGround、H=inWater、J=熔岩格
 * </pre>
 *
 * <p><b>逐标志的现代等价</b>（host 26.3 依据见各 setters 注释）：
 * <ul>
 * <li>j → {@code NodeEvaluator.setCanPassDoors}：{@code WalkNodeEvaluator:434} {@code DOOR_OPEN && !canPassDoors → BLOCKED}
 *     与 canonical {@code alg.java:225} {@code if (!par7 && isWoodenPortal(var12)) return 0} 同向（j=false 时木门/栅栏门/活板门全部不可入）。</li>
 * <li>k → {@code NodeEvaluator.setCanOpenDoors}：{@code WalkNodeEvaluator:430} {@code DOOR_WOOD_CLOSED && canOpenDoors && canPassDoors → WALKABLE_DOOR}
 *     与 canonical {@code alg.java:256} {@code canBePathedInto(...,par6)}（闭门许可）同向；R196 侧 par6 只在 par7 为真时可达，
 *     故 k 的有效性天然是 j&amp;&amp;k，与 {@code :430} 的 {@code canOpenDoors() && canPassDoors} 同构。</li>
 * <li>l → {@code PathNavigation.setCanFloat(!l)} + WATER malus 符号：{@code WalkNodeEvaluator:253}
 *     {@code !isAmphibious() && WATER && !canFloat() → tryFindFirstNonWaterBelow}（水格不可入），
 *     而 canonical {@code alg.java:229-231} 在 avoid_water 时 {@code return -1}（硬阻塞）、false 时水格可入（代价 2）。</li>
 * <li>m → 无法由 host 直接表达（现代 {@code PathNavigation.canUpdatePath()} 恒允许在液体中重取）；本类在
 *     {@link #canUpdatePath()} 里**收紧**为 canonical {@code rf.l()} 的形式，并在 {@link #findPath} 里复刻
 *     {@code alg.java:38-56}：{@code h && H()} 时把 avoid_water 临时置 false，只为这一次搜索（含熔岩格起点抬升语义，
 *     现代起点由 {@code WalkNodeEvaluator.getStart()} 自算，抬升部分见 {@link #findPath} 的 not_changed 说明）。</li>
 * </ul>
 *
 * <p><b>登记（平台边界）</b>：R196 的 A*（{@code alg}）与现代 {@code PathFinder} 不是同一张图（节点/边/代价/启发式全不同），
 * 本类只对齐**标志语义与入口时序**，不试图复刻旧图；此类边界写进回执 {@code patch.not_changed} 与 {@code runtimeChecks}。
 */
public final class MiteNavigatorFlags {
	/** canonical {@code alg.java:30-32}：{@code if (max_path_length > 32.0F) max_path_length = 32.0F;} */
	public static final int R196_MAX_PATH_LENGTH = 32;
	/** canonical {@code alg.java:229-231}：avoid_water 时水格返回 -1（硬阻塞）。 */
	private static final float R196_WATER_BLOCKED = -1.0F;

	/** Per-mob owner, matching og.java:12/51/77. Entity.hashCode() requires an assigned ID in 26.3. */
	public interface Holder {
		MiteNavigatorFlags mite$getR196NavigatorFlags();
	}

	private final Mob mob;
	/** rf.java:11 j */
	private boolean canPassOpenWoodenDoors = true;
	/** rf.java:12 k */
	private boolean canPathThroughClosedWoodenDoors;
	/** rf.java:13 l */
	private boolean avoidsWater;
	/** rf.java:14 m */
	private boolean canEntitySwim;
	/** 安装前该生物的 WATER malus（l=false 时原样恢复，不发明常量）。 */
	private Float originalWaterMalus;
	/** 该生物的 canonical 构造期标志是否已按实体类型落地（装配点一次性置位，避免每次调用重复写）。 */
	private boolean canonicalDefaultsApplied;

	public MiteNavigatorFlags(Mob mob) {
		this.mob = mob;
	}

	/** 取（必要时创建）该生物的 canonical 标志组；同一生物始终同一实例。 */
	public static MiteNavigatorFlags of(Mob mob) {
		return ((Holder) mob).mite$getR196NavigatorFlags();
	}

	/** 首次安装：记住原 WATER malus 并把当前四个标志推给现代导航器（幂等）。 */
	public MiteNavigatorFlags install() {
		if (this.originalWaterMalus == null) {
			this.originalWaterMalus = this.mob.getPathfindingMalus(PathType.WATER);
		}

		this.apply();
		return this;
	}

	// ---------------------------------------------------------------- canonical field accessors

	/** 构造期标志是否已落地（实体装配点第一帧置位，见 {@link #markCanonicalDefaultsApplied()}）。 */
	public boolean canonicalDefaultsApplied() {
		return this.canonicalDefaultsApplied;
	}

	public MiteNavigatorFlags markCanonicalDefaultsApplied() {
		this.canonicalDefaultsApplied = true;
		return this;
	}

	/** rf.java:34-36 {@code c(boolean)} / :11 {@code j}。 */
	public void setCanPassOpenWoodenDoors(boolean value) {
		this.canPassOpenWoodenDoors = value;
		this.apply();
	}

	public boolean canPassOpenWoodenDoors() {
		return this.canPassOpenWoodenDoors;
	}

	/** rf.java:30-32 {@code b(boolean)} / :38-40 {@code c()}。 */
	public void setCanPathThroughClosedWoodenDoors(boolean value) {
		this.canPathThroughClosedWoodenDoors = value;
		this.apply();
	}

	public boolean canPathThroughClosedWoodenDoors() {
		return this.canPathThroughClosedWoodenDoors;
	}

	/** rf.java:22-24 {@code a(boolean)} / :26-28 {@code a()}。 */
	public void setAvoidsWater(boolean value) {
		this.avoidsWater = value;
		this.apply();
	}

	public boolean avoidsWater() {
		return this.avoidsWater;
	}

	/** rf.java:50-52 {@code e(boolean)}（canonical 无对应 getter，仅为对称提供）。 */
	public void setCanEntitySwim(boolean value) {
		this.canEntitySwim = value;
	}

	public boolean canEntitySwim() {
		return this.canEntitySwim;
	}

	// ---------------------------------------------------------------- modern push

	private void apply() {
		PathNavigation navigation = this.mob.getNavigation();
		navigation.getNodeEvaluator().setCanPassDoors(this.canPassOpenWoodenDoors);
		navigation.setCanOpenDoors(this.canPathThroughClosedWoodenDoors);
		navigation.setCanFloat(!this.avoidsWater);
		this.mob.setPathfindingMalus(PathType.WATER,
				this.avoidsWater ? R196_WATER_BLOCKED : this.originalWaterMalus());
	}

	private float originalWaterMalus() {
		return this.originalWaterMalus != null ? this.originalWaterMalus : this.mob.getPathfindingMalus(PathType.WATER);
	}

	// ---------------------------------------------------------------- path entry (rf.getPathToXYZ)

	/** rf.java:204-206 {@code l()}：{@code onGround || (m && (inWater || inLava))}。 */
	public boolean canUpdatePath() {
		return this.mob.onGround() || (this.canEntitySwim && isInsideLiquid());
	}

	/** canonical {@code rf.java:208-210} {@code m()} = {@code H() || J()}（inWater || 熔岩格）。 */
	private boolean isInsideLiquid() {
		return isInsideWater() || isInsideLavaCells(this.mob);
	}

	/**
	 * canonical {@code nn.java:1368 H()} = {@code this.ae}（每 tick 由材质水扫描置位的「在水中」标志）。
	 *
	 * <p>R196 判水按**方块材质**：{@code abw.java:2938-2941}
	 * {@code aqz.getBlock(this.a(x,y,z)).cU == par2Material}（{@code akc.h} = Material.water），
	 * 因此 waterlogged 形态的楼梯/台阶（材质是木头或石头）在 R196 里**不算水**。
	 * 端口据此用 {@link MiteFluidQuery#scanWater} 的方块材质口径，而**不用**宿主
	 * {@code Entity.isInWater()}（后者按流体状态判定，会把 waterlogged 方块算成水）。
	 */
	private boolean isInsideWater() {
		return MiteFluidQuery.scanWater(MiteFluidQuery.skewedWaterBox(this.mob), this.mob, this.mob.level(), false);
	}

	/**
	 * canonical {@code nn.java:1444 getAsEntityLiving().J()}：包围盒按 (-0.1,-0.4,-0.1) 收缩后与**熔岩材质格**相交。
	 * （{@code EntityAIGetOutOfLava.a()} 与本类共用同一判定，避免两份漂移。）
	 */
	public static boolean isInsideLavaCells(Mob mob) {
		var box = mob.getBoundingBox().inflate(-(double) 0.1F, -(double) 0.4F, -(double) 0.1F);
		for (int x = Mth.floor(box.minX); x < Mth.floor(box.maxX + 1.0D); x++) {
			for (int y = Mth.floor(box.minY); y < Mth.floor(box.maxY + 1.0D); y++) {
				for (int z = Mth.floor(box.minZ); z < Mth.floor(box.maxZ + 1.0D); z++) {
					BlockState state = mob.level().getBlockState(new BlockPos(x, y, z));
					if (state.getFluidState().is(FluidTags.LAVA)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/**
	 * canonical {@code rf.java:62-64 getPathToXYZ} + {@code alg.java:29-58} 的入口时序：
	 * ① {@code !l()} → null；② {@code max_path_length} 限 32；③ {@code h && H()} → 本次搜索内 {@code avoid_water=false}。
	 *
	 * <p><b>后端语义差异（已核对，登记为未闭合项，见 F-0942/F-0943）</b>：
	 * canonical {@code max_path_length} 是「候选节点到**目标点**的距离上限」——
	 * {@code alg.java:112 par5_sq = max_path_length * max_path_length}，随后
	 * {@code alg.java:113/117/121/125 varN.distanceToSq(par4PathPoint) < par5_sq}，而 {@code par4PathPoint} 即目标点
	 * （{@code alg.java:79} 传入 {@code par3PathPoint}）。现代 {@code PathFinder} 没有等价参数：
	 * {@code PathFinder.java:106 if (!(current.distanceTo(from) >= maxPathLength))} 与
	 * {@code PathFinder.java:114 neighbor.walkedDistance < maxPathLength} 表达的是「距**起点**的已走距离上限」，
	 * 而 {@code PathFinder.java:92 current.distanceManhattan(target) <= reachRange} 是到达容差。
	 * 二者方向不同（目标球 vs 起点预算），无法用现有宿主 API 互换；本方法沿用
	 * {@code createPath(target, 0, clamped)}（{@code reachRange=0} 精确到达 + {@code maxPathLength=clamped}），
	 * 并把差异原样登记，不冒称等价。
	 */
	public Path findPath(int x, int y, int z, int maxRange) {
		return this.findPath(new BlockPos(x, y, z), maxRange);
	}

	/** tv:181 / EntityBoneLord:177,190 call world.a, not the rf navigation front door.
	 * Keep the host graph adapter, but never apply the navigator's onGround gate or reach tolerance. */
	public static Path findWorldPath(Mob mob, BlockPos target, int maxRange) {
		MiteNavigatorFlags flags = of(mob);
		flags.apply();
		int length = Math.min(maxRange, R196_MAX_PATH_LENGTH);
		BlockPos from = mob.blockPosition();
		int radius = length + 8;
		var region = new net.minecraft.world.level.PathNavigationRegion(mob.level(),
				from.offset(-radius, -radius, -radius), from.offset(radius, radius, radius));
		var finder = ((com.mite.mixin.R196WorldPathFinderAccessor)mob.getNavigation()).mite$r196WorldPathFinder();
		return finder.findPath(region, mob, java.util.Set.of(target), length, 0, 1.0F);
	}

	public Path findPath(BlockPos target, int maxRange) {
		if (!this.canUpdatePath()) {
			return null; // rf.java:62 !l() → null
		}

		int clamped = Math.min(maxRange, R196_MAX_PATH_LENGTH); // alg.java:30-32
		boolean savedAvoidsWater = this.avoidsWater;
		boolean temporarilyCleared = false;

		if (this.canEntitySwim && isInsideWater() && this.avoidsWater) {
			// alg.java:38-47 门槛是 h && H()——H() 只含**水**（J() 熔岩不在其内），故这里用 isInsideWater()
			this.avoidsWater = false;
			this.apply();
			temporarilyCleared = true;
		}

		try {
			return this.mob.getNavigation().createPath(target, 0, clamped);
		} finally {
			if (temporarilyCleared) {
				this.avoidsWater = savedAvoidsWater;
				this.apply();
			}
		}
	}
}
