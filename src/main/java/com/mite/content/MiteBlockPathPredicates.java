package com.mite.content;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 寻路方块谓词的 W04 侧可复用半。
 *
 * <p><b>来源（canonical，逐行对照）</b>：
 * <ul>
 *   <li>{@code reference/MITE-R196-verified-src/aqz.java:733-749}
 *       {@code canBePathedInto(abw,int,int,int,nn,boolean)}：{@code isNeverSolid} ⇒ true；
 *       {@code isPortal} ⇒ {@code isOpenPortal} 或（{@code allow_closed_wooden_portals &&
 *       isWoodenPortal}）；否则 {@code isAlwaysSolid ? false : !isSolid(...)}。</li>
 *   <li>{@code reference/MITE-R196-verified-src/abw.java:6210-6217}
 *       {@code canBlockBePathedInto}：未加载 ⇒ false；block_id==0 ⇒ true；否则委派方块实例。</li>
 *   <li>{@code reference/MITE-R196-verified-src/aqz.java:751-753} 基类 {@code d()} 返回 0。</li>
 *   <li>{@code reference/MITE-R196-verified-src/amy.java:35} 轨道基类 {@code d()} == 9。</li>
 *   <li>{@code reference/MITE-R196-verified-src/aoh.java:84} 栅栏 {@code d()} == 11
 *       （实例见 {@code aqz.java:125} planks_oak fence、{@code aqz.java:152} nether_brick fence）。</li>
 *   <li>{@code reference/MITE-R196-verified-src/arn.java:18} 圆石墙 {@code d()} == 32
 *       （实例见 {@code aqz.java:178} cobbleWall）。</li>
 * </ul>
 *
 * <p><b>档位与 solid 的数据来源</b>：{@code d()} 的 0/9/10/11/32 五档由显式登记 + 26.3 tag 族
 * （{@code RAILS/STAIRS/FENCES/WALLS}）给出，族一一对应 1.6.4 的方块类；canonical
 * {@code is_solid[metadata]} 直接复用 W09 的 per-metadata 表 {@link MiteR196BlockProps#isSolid}，
 * 只有「该方块无 R196 id 映射」时才退回碰撞形状近似并已记诊断。
 *
 * <p><b>PORT-ADAPT 标注</b>：1.6.4 的 {@code isNeverSolid/isAlwaysSolid/isSolid(metadata)}
 * 是每方块布尔表 + metadata 查表，26.3 无同构入口，故以 {@code BlockState} 的
 * {@code isAir/liquid/isSolidRender/getCollisionShape} 逐项对应，映射关系见各私有方法注释；
 * 世界相关分支（{@code isOpenPortal(world,x,y,z)}、{@code isSolid(world,x,y,z)}）按
 * 26.3 形态退化为状态无关判定，差异点写在各方法注释里。
 */
public final class MiteBlockPathPredicates {
	/** 未登记档位。canonical {@code aqz.java:751-753} 基类 {@code d()} 返回 0。 */
	public static final int UNMAPPED = 0;

	/** 端口 Block → 路径档位（d()）显式映射；缺项返回 {@link #UNMAPPED}。 */
	private static final Map<Block, Integer> PATH_LENGTHS = new ConcurrentHashMap<>();

	static {
		// amy.java:35 —— 轨道基类 d() == 9（1.6.4 四种轨道同为 amy 实例）。
		registerLength(Blocks.RAIL, 9);
		registerLength(Blocks.POWERED_RAIL, 9);
		registerLength(Blocks.DETECTOR_RAIL, 9);
		registerLength(Blocks.ACTIVATOR_RAIL, 9);

		// aoh.java:84 —— 栅栏 d() == 11；canonical 只证了 aqz:125 / aqz:152 两个实例，
		// 其余木种栅栏（26.3 tag-only 方块族）留给共享方块表 owner 决定是否补登记。
		registerLength(Blocks.OAK_FENCE, 11);
		registerLength(Blocks.NETHER_BRICK_FENCE, 11);

		// arn.java:18 —— 圆石墙 d() == 32；canonical 只证了 aqz:178 的 cobbleWall，
		// 苔石墙同为 arn 实例（1.6.4 同一类），此处一并登记。
		registerLength(Blocks.COBBLESTONE_WALL, 32);
		registerLength(Blocks.MOSSY_COBBLESTONE_WALL, 32);
	}

	private MiteBlockPathPredicates() {
	}

	/**
	 * 登记一个端口的 Block → 路径档位。幂等：已登记同值时直接忽略；不同值覆盖（供 owner 纠错）。
	 *
	 * @param block  端口方块
	 * @param length 档位（canonical {@code d()} 的返回值；目前已知 0/9/11/32）
	 */
	public static void registerLength(Block block, int length) {
		if (block == null) {
			return;
		}
		PATH_LENGTHS.put(block, length);
	}

	/**
	 * canonical {@code aqz.d()}（{@code aqz.java:751-753} 基类 0，覆写见 {@code amy.java:35}、
	 * {@code aoh.java:84}、{@code arn.java:18}）。
	 *
	 * @param state 端口方块状态
	 * @return 档位；未登记返回 {@link #UNMAPPED}
	 */
	public static int pathLength(BlockState state) {
		if (state == null) {
			return UNMAPPED;
		}
		Integer length = PATH_LENGTHS.get(state.getBlock());
		if (length != null) {
			return length;
		}
		// 1.6.4 把档位挂在方块类上；26.3 用 tag 表达同一族 ⇒ 类分派退化为 tag 分派（族一一对应）。
		if (state.is(net.minecraft.tags.BlockTags.RAILS)) {
			return 9;   // amy.java:35 —— 轨道基类
		}
		if (state.is(net.minecraft.tags.BlockTags.STAIRS)) {
			return 10;  // pl.java:129-131 b(int)：gradedStep 判据 d() == 10
		}
		if (state.is(net.minecraft.tags.BlockTags.FENCES)) {
			return 11;  // aoh.java:84 —— 栅栏
		}
		if (state.is(net.minecraft.tags.BlockTags.WALLS)) {
			return 32;  // arn.java:18 —— 墙
		}
		return UNMAPPED;
	}

	/** 单参重载：canonical 调用方的 {@code allow_closed_wooden_portals} 为 true。 */
	public static boolean canBePathedInto(BlockState state) {
		return canBePathedInto(state, true);
	}

	/**
	 * canonical {@code aqz.java:733-749}（{@code canBePathedInto}）。
	 *
	 * @param state                    端口方块状态
	 * @param allowClosedWoodenPortals canonical {@code allow_closed_wooden_portals} 参数
	 * @return 是否可被寻路穿入
	 */
	public static boolean canBePathedInto(BlockState state, boolean allowClosedWoodenPortals) {
		if (state == null) {
			return true;
		}
		if (isNeverSolid(state)) { // aqz:734-736
			return true;
		}
		if (isPortal(state)) { // aqz:738-746
			if (isOpenPortal(state)) {
				return true;
			}
			if (allowClosedWoodenPortals && isWoodenPortal(state)) {
				return true;
			}
		}
		// aqz:748 —— 穿过 portal 分支后仍可能落到实体判定。
		return isAlwaysSolid(state) ? false : !isSolid(state);
	}

	/**
	 * canonical {@code aqz.isNeverSolid()}（{@code is_never_solid} 标志）。
	 *
	 * <p>PORT-ADAPT：1.6.4 对空气/流体/植物置该标志；26.3 无同名字段，此处取
	 * {@code isAir() || liquid()}（植物类由 {@link #isSolid(BlockState)} 的空碰撞形状覆盖）。
	 */
	private static boolean isNeverSolid(BlockState state) {
		return state.isAir() || state.liquid();
	}

	/**
	 * canonical {@code aqz.isPortal()}（{@code aqz.java:1446-1448} 基类 false）。
	 * 端口只存在下界/末地传送门；MITE 的木门传送门（{@code aqz.java:729-731} 的 aJ/bp/bA）
	 * 未移植，故此处显式枚举两个现代传送门方块。
	 */
	private static boolean isPortal(BlockState state) {
		// J2-14: R196 isPortal() is overridden only by doors anz:556, fence gates aog:144, trapdoors ari:212.
		Block block = state.getBlock();
		return block instanceof net.minecraft.world.level.block.DoorBlock
				|| block instanceof net.minecraft.world.level.block.FenceGateBlock
				|| block instanceof net.minecraft.world.level.block.TrapDoorBlock;
	}

	/**
	 * canonical {@code aqz.isOpenPortal(abw,x,y,z)}（{@code aqz.java:1450-1452} 基类 false，
	 * 传送门方块覆写为查 metadata/邻接）。
	 *
	 * <p>PORT-ADAPT：26.3 的 {@code NETHER_PORTAL} 没有开合状态（被遮挡时整块移除，
	 * {@code NETHER_PORTAL} 的 {@code axis} 只描述朝向），故“存在即视为 open”。
	 */
	private static boolean isOpenPortal(BlockState state) {
		// J2-14: anz:561-569 (door, both halves carry OPEN in 26.3), aog:149 m_(meta), ari:217 isOpen(meta).
		return state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)
				&& state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN);
	}

	/** canonical {@code aqz.java:729-731} isWoodenPortal(): aJ wooden door / bp wooden trapdoor / bA fence gate. */
	private static boolean isWoodenPortal(BlockState state) {
		return state.is(net.minecraft.tags.BlockTags.WOODEN_DOORS)
				|| state.is(net.minecraft.tags.BlockTags.WOODEN_TRAPDOORS)
				|| state.is(net.minecraft.tags.BlockTags.FENCE_GATES);
	}

	/**
	 * canonical {@code aqz.isAlwaysSolid()}（{@code is_always_solid} 标志，{@code aqz.java:1031-1033}）。
	 *
	 * <p>PORT-ADAPT：1.6.4 的该标志对不透明整方块为真，26.3 用 {@code isSolidRender()}
	 * （{@code reference/mc-26.3-src/net/minecraft/world/level/block/state/BlockBehaviour.java:660}）
	 * 对应。
	 */
	private static boolean isAlwaysSolid(BlockState state) {
		return state.isSolidRender();
	}

	/**
	 * canonical {@code aqz.isSolid(acf,x,y,z)}（{@code aqz.java:2234-2239}：先 alwaysSolid，
	 * 再 neverSolid，否则查 metadata 的 {@code is_solid} 表）。
	 *
	 * <p>PORT-ADAPT：26.3 无 metadata 布尔表，用碰撞形状是否为空代表该 metadata 的 solid 位
	 * （{@code BlockBehaviour.java:680} 的 {@code getCollisionShape(BlockGetter, BlockPos)}）。
	 */
	private static boolean isSolid(BlockState state) {
		if (isAlwaysSolid(state)) {
			return true; // aqz:2235-2236
		}
		if (isNeverSolid(state)) {
			return false; // aqz:2238
		}
		// aqz:2238 尾部：is_solid[metadata]。26.3 的 static 入口是 W09 的 per-metadata 表
		// （MiteR196BlockProps.isSolid，数据源 r196_block_solid.tsv，221 id × 16 metadata）。
		switch (MiteR196BlockProps.isSolid(state)) {
			case TRUE:
				return true;
			case FALSE:
				return false;
			default:
				break;
		}
		// PORT-ADAPT：该端口方块没有 R196 id 映射（表返回 UNKNOWN，且已记诊断）时，只能退回碰撞形状空判定。
		return !state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
	}
}
