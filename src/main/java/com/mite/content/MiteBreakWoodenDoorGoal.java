package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

import java.util.EnumSet;

/**
 * R196「破木门/木栅栏门/活板门」goal（canonical {@code pj extends pm}）的端口载体。
 *
 * <pre>
 * pm:16-58  a()：要求 {@code !!a.G}（**水平被阻挡**，nn:1149-1152 {@code G = 水平碰撞}）；
 *                 取 {@code a.k().e()} = 当前路径，{@code alf.e()}=当前索引、{@code alf.d()}=总长
 *                 ⇒ 扫描 {@code i in [0, min(索引+2, 总长))}，每点先 y+1 再 y，
 *                 仅当 {@code a.e(b, a.v, d) <= 2.25}（离*列*距离，y 取**实体自身 y**）才 findUsableDoor；
 *                 路径扫描失败后退回脚下 {@code floor(u), floor(v+1), floor(w)}，再退 {@code y-1}。
 * pm:82-85  findUsableDoor = {@code alg.isWoodenPortal(id)}（aqz.aJ 门 / aqz.bp 栅栏门 / aqz.bA 活板门）
 * pm:60-63  b() = {@code !f}；c() 记 g/h 起始偏移；e() 计算 {@code var3 = g*dx + h*dz < 0} ⇒ f = true
 * pj:9-18   a()：活板门只在 {@code target instanceof uf}（玩家）时才破；要求 mobGriefing；
 *                 且 {@code alg.isAClosedWoodenPortal}（门看上/下半与 open 位；栅栏门/活板门看 open 位）
 * pj:26-30  b()：{@code i <= ticks && 仍关闭 && dist < 4.0}（**不调用** pm.b() 的 f 判定）
 * pj:32-36  d()：{@code destroyBlockProgress(entityId, pos, -1)}
 * pj:38-69  e()：{@code refreshDespawnCounter(-400)}（nn:2799 只在当前值更大时压到 -400）；
 *                 {@code nextInt(20)==0} ⇒ aux 1010 + 2001（data = 方块 id + meta&lt;&lt;12 + SFX 标志）；
 *                 {@code i += (int)(getStrVsTargetBlock() + 0.5F)}，夹到 ticks；
 *                 {@code (int)(i / ticks * 10)} 变化才下发破坏进度；
 *                 {@code i == ticks && world.r == 3}（**仅 HARD**）⇒ 门上半先清下半再破坏，发 1012 + 2001
 * pj:79-93  ticks = (门 1920 / 其它 480) /（土元素 4/6/8，端口无该实体）/（狂暴 ⇒ /2）
 * pj:95-108 getStrVsTargetBlock = 手持 xj 工具 max(getStrVsBlock, 1.0F)，否则 1.0F
 * </pre>
 *
 * <p><b>端口映射</b>：
 * <ul>
 *   <li>{@code a.G} ⇒ {@link net.minecraft.world.entity.Entity#horizontalCollision}（同一语义字段）。</li>
 *   <li>{@code world.f(entityId, x, y, z, progress)} ⇒ {@code Level#destroyBlockProgress(int, BlockPos, int)}。</li>
 *   <li>{@code world.e(sfx, x, y, z, data)} ⇒ {@code Level#levelEvent(int, BlockPos, int)}；
 *       data 低 12 位里的「方块 id + meta&lt;&lt;12」在现代由 {@link Block#getId(BlockState)} 完整承载
 *       （state 已含 meta）。</li>
 *   <li>2001 的 R196 标志位 {@code SFX_2001_SUPPRESS_SOUND}(bit17)/{@code SFX_2001_FOR_AI_BREAK_DOOR}(bit19)
 *       （bfl:87/89）在现代 2001 载荷里无对应语义，端口既有先例见
 *       {@code R196SilkGlassBreakMixin} + {@code MiteSilkGlassEvent} 的「另发事件 id + 客户端分派」通道；
 *       该客户端一半属跨所有权（客户端窗口），本类先按 R196 顺序原样发出 2001（只带 state id）。</li>
 *   <li>{@code world.i(x, y, z)}（门本体破坏，不掉落）⇒ {@link Level#removeBlock(BlockPos, boolean)}；
 *       门上下半的联动由现代 {@code DoorBlock} 自身的 double-block 形状更新完成，等价于 canonical
 *       {@code setBlockToAir(top ? y-1 : door)} 之后再移除。</li>
 *   <li>{@code EntityEarthElemental} 的 4/6/8 加速分支：端口尚无该实体，保留注释与 {@link #ticksToBreak()} 的
 *       {@code instanceOf} 扩展点。</li>
 * </ul>
 *
 * <p><b>节拍</b>：1.6.4 每个 priority 同时只跑一个 task ⇒ 本 goal 取 {@link Flag#MOVE}，
 * 破坏期间压制其它 MOVE goal（与 1.6.4 的独占一致）。
 */
public class MiteBreakWoodenDoorGoal extends Goal {
	/** canonical pj:80 门（aqz.aJ）1920 tick；其它（栅栏门/活板门）480 tick。 */
	private static final int TICKS_WOODEN_DOOR = 1920;
	private static final int TICKS_OTHER_PORTAL = 480;
	/** canonical nn:2799 + pj:41：refreshDespawnCounter(-400)。 */
	private static final int DESPAWN_REFRESH = -400;
	/** R196 bfl:87 SFX_2001_SUPPRESS_SOUND = 1 &lt;&lt; 17。 */
	public static final int SFX_2001_SUPPRESS_SOUND = 1 << 17;
	/** R196 bfl:89 SFX_2001_FOR_AI_BREAK_DOOR = 1 &lt;&lt; 19。 */
	public static final int SFX_2001_FOR_AI_BREAK_DOOR = 1 << 19;

	private final Mob mob;
	/** canonical pj:2 {@code i}：累计破坏量。 */
	private int progress;
	/** canonical pj:3 {@code j}：上次下发的进度格（-1 = 未下发）。 */
	private int lastSentProgress = -1;
	/** canonical pm:68-69 {@code g/h}：开始时的门-实体水平偏移，用于 pm:76 的「背向」判定。 */
	private float startDx;
	private float startDz;
	/** canonical pm:7 {@code f}：门已在背后（pj.b() 不读它，此处仅保持 pm.e() 的完整语义）。 */
	private boolean doorBehind;
	/** canonical pm:3-5 {@code b/c/d}。 */
	private BlockPos doorPos;
	/** canonical pm:6 {@code e}：命中方块（这里保留快照，运行期一律读实时状态）。 */
	private BlockState doorState;

	public MiteBreakWoodenDoorGoal(Mob mob) {
		this.mob = mob;
		this.setFlags(EnumSet.of(Flag.MOVE));
	}

	/** pj:9-18 = pm.a() + 活板门/玩家、mobGriefing、仍关闭 三道附加门。 */
	@Override
	public boolean canUse() {
		if (!this.mob.horizontalCollision) { // pm:17 !a.G
			return false;
		}

		if (!this.mite$scanForDoor()) {
			return false;
		}

		// pj:14：活板门只在锁定玩家时才破（R196 uf = ServerPlayer/EntityPlayer；现代逻辑端即 ServerPlayer，
		// 这里按「玩家」判定——目标只可能是玩家实体之一，客户端玩家不参与服务端目标选择）。
		BlockState hit = this.mite$liveState();
		if (hit.getBlock() instanceof TrapDoorBlock
				&& !(this.mob.getTarget() instanceof net.minecraft.world.entity.player.Player)) {
			return false;
		}

		// pj:16 world.O().b("mobGriefing")
		if (this.mob.level() instanceof net.minecraft.server.level.ServerLevel serverLevel && !serverLevel.getGameRules().get(GameRules.MOB_GRIEFING)) {
			return false;
		}

		return MiteBreakWoodenDoorGoal.mite$isAClosedWoodenPortal(this.mob.level(), this.doorPos, hit);
	}

	/** pm:16-58 的路径扫描 + 脚下回退。 */
	private boolean mite$scanForDoor() {
		Path path = this.mob.getNavigation().getPath();
		// pm:23 gates BOTH the path scan and the final feet fallback.
		if (path == null || path.isDone()
				|| !MiteNavigatorFlags.of(this.mob).canPathThroughClosedWoodenDoors()) return false;

		if (path != null && !path.isDone()) { // pm:23 var2 != null && !var2.b() && navigator 有路
			int limit = Math.min(path.getNodeCount(), path.getNextNodeIndex() + 2); // pm:24 min(e()+2, d())

			for (int i = 0; i < limit; i++) {
				Node node = path.getNode(i);
				int x = node.x;
				int z = node.z;

				// pm:27-34：先 y+1（头部高度），距离门所在*列* <= 2.25 才 findUsableDoor
				if (this.mite$tryDoor(x, node.y + 1, z)) {
					return true;
				}

				// pm:36-42：再 y（脚部高度）
				if (this.mite$tryDoor(x, node.y, z)) {
					return true;
				}
			}
		}

		// pm:45-51：退回脚下 floor(u), floor(v+1), floor(w)，失败再 y-1
		int x = net.minecraft.util.Mth.floor(this.mob.getX());
		int y = net.minecraft.util.Mth.floor(this.mob.getY() + 1.0D);
		int z = net.minecraft.util.Mth.floor(this.mob.getZ());

		if (this.mite$tryDoor(x, y, z)) {
			return true;
		}

		return this.mite$tryDoor(x, y - 1, z);
	}

	/** pm:29-42 的「距离门口列 <= 2.25」+ pm:82-85 findUsableDoor。 */
	private boolean mite$tryDoor(int x, int y, int z) {
		// canonical a.e(b, a.v, d)：y 用**实体自身 y**，x/z 用整数方块坐标（无 +0.5）
		if (this.mob.distanceToSqr((double) x, this.mob.getY(), (double) z) > 2.25D) {
			return false;
		}

		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = this.mob.level().getBlockState(pos);

		if (!MiteBreakWoodenDoorGoal.mite$isWoodenPortal(state)) {
			return false;
		}

		this.doorPos = pos;
		this.doorState = state;
		return true;
	}

	/** alg.java:198-200 isWoodenPortal：aqz.aJ 木门 / aqz.bp 栅栏门 / aqz.bA 木活板门（AI-U16：排除铁门/铁活板门）。 */
	private static boolean mite$isWoodenPortal(BlockState state) {
		Block block = state.getBlock();
		return mite$isWoodenDoor(state) || block instanceof FenceGateBlock
				|| (block instanceof TrapDoorBlock && block != net.minecraft.world.level.block.Blocks.IRON_TRAPDOOR);
	}

	/** aqz.aJ 木门（R196 只有一种木门；现代各木种木门均映射为它，铁门 aqz.aM 除外）。 */
	private static boolean mite$isWoodenDoor(BlockState state) {
		Block block = state.getBlock();
		return block instanceof DoorBlock && block != net.minecraft.world.level.block.Blocks.IRON_DOOR;
	}

	/** alg:202-213 isAClosedWoodenPortal。 */
	private static boolean mite$isAClosedWoodenPortal(Level level, BlockPos pos, BlockState state) {
		Block block = state.getBlock();

		if (block instanceof DoorBlock) {
			if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
				// alg:205-206：上半沿 y-1 递归（下半才是 open 位的权威）
				BlockPos below = pos.below();
				return MiteBreakWoodenDoorGoal.mite$isAClosedWoodenPortal(level, below, level.getBlockState(below));
			}

			return !state.getValue(DoorBlock.OPEN);
		}

		if (block instanceof FenceGateBlock) {
			return !state.getValue(FenceGateBlock.OPEN);
		}

		if (block instanceof TrapDoorBlock) {
			return !state.getValue(TrapDoorBlock.OPEN);
		}

		return false;
	}

	/** pj:26-30：{@code i <= ticks && 仍关闭 && dist < 4.0}（无 pm.b() 的 f 判定）。 */
	@Override
	public boolean canContinueToUse() {
		if (this.doorPos == null) {
			return false;
		}

		BlockState hit = this.mite$liveState();

		if (!MiteBreakWoodenDoorGoal.mite$isWoodenPortal(hit)) {
			return false;
		}

		double distanceSqr = this.mob.distanceToSqr(
				(double) this.doorPos.getX(), (double) this.doorPos.getY(), (double) this.doorPos.getZ());

		return this.progress <= this.ticksToBreak()
				&& MiteBreakWoodenDoorGoal.mite$isAClosedWoodenPortal(this.mob.level(), this.doorPos, hit)
				&& distanceSqr < 4.0D;
	}

	/** pj:20-24 c() = pm.c() + {@code i = 0}。 */
	@Override
	public void start() {
		this.doorBehind = false;
		this.startDx = (float) ((double) this.doorPos.getX() + 0.5D - this.mob.getX());
		this.startDz = (float) ((double) this.doorPos.getZ() + 0.5D - this.mob.getZ());
		this.progress = 0;
	}

	/** pj:32-36 d()：复位破坏进度显示。 */
	@Override
	public void stop() {
		if (this.doorPos != null) {
			this.mob.level().destroyBlockProgress(this.mob.getId(), this.doorPos, -1);
		}

		this.lastSentProgress = -1;
		this.doorPos = null;
		this.doorState = null;
	}

	/** pj:38-69 e()（先 pm:72-80 e()）。 */
	@Override
	public void tick() {
		if (this.doorPos == null) {
			return;
		}

		Level level = this.mob.level();
		BlockState hit = this.mite$liveState();

		// pm:74-79：门在背后（朝向点积 < 0）⇒ f = true（pj.b() 不消费，保持语义完整）
		float dx = (float) ((double) this.doorPos.getX() + 0.5D - this.mob.getX());
		float dz = (float) ((double) this.doorPos.getZ() + 0.5D - this.mob.getZ());

		if (this.startDx * dx + this.startDz * dz < 0.0F) {
			this.doorBehind = true;
		}

		// pj:41 refreshDespawnCounter(-400)：nn:2799 只降不升
		if (this.mob.getNoActionTime() > DESPAWN_REFRESH) {
			this.mob.setNoActionTime(DESPAWN_REFRESH);
		}

		int encoded = MiteBreakWoodenDoorGoal.mite$encodeState(hit);

		// pj:43-46
		if (this.mob.getRandom().nextInt(20) == 0) {
			level.levelEvent(1010, this.doorPos, 0);
			// pj:45 = e(2001, ..., block.cF + (meta<<12) + SUPPRESS_SOUND + FOR_AI_BREAK_DOOR)：
			// 位 17/19 在 26.3 的 2001 数据里没有空位（数据即状态 id），故用独立事件 id 承载同一语义。
			level.levelEvent(MiteR196DoorDamageEvent.ID, this.doorPos, encoded);
		}

		// pj:48-52
		this.progress += (int) (this.mite$strVsTargetBlock(hit) + 0.5F);
		int ticks = this.ticksToBreak();

		if (this.progress > ticks) {
			this.progress = ticks;
		}

		// pj:54-58
		int shown = (int) ((float) this.progress / (float) ticks * 10.0F);

		if (shown != this.lastSentProgress) {
			level.destroyBlockProgress(this.mob.getId(), this.doorPos, shown);
			this.lastSentProgress = shown;
		}

		// pj:60-68：只有 HARD（world.r == 3）才真正破坏
		if (this.progress == ticks && level.getDifficulty() == Difficulty.HARD) {
			if (hit.getBlock() instanceof DoorBlock && hit.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
				// pj:61-63 setBlockToAir(b, c-1, d, 2)：门上半先清掉下半（flag 2 = 只同步，不触发邻块更新）
				level.setBlock(this.doorPos.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
			}

			// pj:65 world.i(x, y, z)：破坏本体、不掉落
			level.removeBlock(this.doorPos, false);
			level.levelEvent(1012, this.doorPos, 0);
			level.levelEvent(2001, this.doorPos, encoded);
		}
	}

	/** pj:79-93。 */
	private int ticksToBreak() {
		// AI-U16：pj.java:80 仅 aqz.aJ（木门）= 1920；铁门非 isWoodenPortal。
		int ticks = mite$isWoodenDoor(this.mite$liveState()) ? TICKS_WOODEN_DOOR : TICKS_OTHER_PORTAL;

		// AI-U17：pj.java:81-89 EntityEarthElemental：普通黏土 /4、硬化黏土 /6、其余 /8。
		if (this.mob instanceof MiteEarthElemental elemental) {
			if (elemental.isNormalClay()) {
				ticks /= 4;
			} else if (elemental.isHardenedClay()) {
				ticks /= 6;
			} else {
				ticks /= 8;
			}
		}
		return MiteFrenzy.isFrenzied(this.mob) ? ticks / 2 : ticks; // pj:92
	}

	/** pj:95-108。 */
	private float mite$strVsTargetBlock(BlockState hit) {
		ItemStack held = this.mob.getMainHandItem();

		if (held.isEmpty()) {
			return 1.0F;
		}

		// canonical xj（ItemTool）.getStrVsBlock(block, metadata)：现代即按 state 取工具挖掘速度；
		// 非工具返回 1.0F，再由 max(., 1.0F) 兜底。
		MiteToolStats.Tool tool = MiteToolStats.of(held);
		// AI-U18：pj.java:101-105 只有 held instanceof xj（工具）才取 xj.getStrVsBlock，否则 1.0F。
		if (tool == null) {
			return 1.0F;
		}
		return Math.max(MiteToolStats.miningSpeed(tool, hit), 1.0F);
	}

	private BlockState mite$liveState() {
		return this.mob.level().getBlockState(this.doorPos);
	}

	/**
	 * canonical pj:45/67 {@code this.e.cF + (metadata << 12)}：低 12 位方块 id + meta&lt;&lt;12。
	 * 现代 block state 已把 meta 编进 id，故用 {@link Block#getId(BlockState)} 等价承载。
	 */
	private static int mite$encodeState(BlockState state) {
		return Block.getId(state);
	}
}
