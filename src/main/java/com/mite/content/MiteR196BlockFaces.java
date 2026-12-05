package com.mite.content;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * R196「标准形方块 / 面平整坚实」判定表（canonical {@code aqz}，逐行取证）。
 *
 * <p>canonical 语义（{@code reference/MITE-R196-verified-src/aqz.java}）：
 * <ul>
 *   <li>{@code isStandardFormCube(boolean[], int)} 默认 <b>true</b>（{@code aqz.java:2188-2190}），
 *       由各类按 metadata 覆写；</li>
 *   <li>{@code isSolidStandardFormCube(metadata)}（{@code aqz.java:1051-1057}）=
 *       {@code isAlwaysSolid ? true : (isNeverSolid ? false : isSolid(metadata) && isStandardFormCube(metadata))}；</li>
 *   <li>{@code isFaceFlatAndSolid(int metadata, EnumFace face)} 默认
 *       （{@code aqz.java:1080-1082}）= {@code isAlwaysSolidStandardFormCube() || isSolidStandardFormCube(metadata)}
 *       —— <b>默认实现忽略 face</b>；</li>
 *   <li>{@code isTopFlatAndSolid(metadata)}（{@code aqz.java:1493}）= {@code isFaceFlatAndSolid(metadata, TOP)}。</li>
 * </ul>
 *
 * <p>覆写族全表（canonical 全量 grep {@code isStandardFormCube}/{@code isFaceFlatAndSolid} 后逐类读源）：
 * <ul>
 *   <li>{@code BlockSlab.java:80-82}：{@code isBottom ? face.isBottom() : face.isTop()}（单台阶与双台阶块都走这条）；</li>
 *   <li>{@code aqp.java:362-383}（stairs，metadata 0..7）：0→east|bottom，1→west|bottom，2→south|bottom，
 *       3→north|bottom，4→east|top，5→west|top，6→south|top，7→north|top；</li>
 *   <li>{@code ari.java:222-228}（trapdoor）：{@code !face.isSide() && !isOpen} 时
 *       {@code isLower ? face.isBottom() : face.isTop()}，否则 false；</li>
 *   <li>{@code ast.java:480-482/491-493}（piston）：未伸出 {@code !e(metadata)} ⇒ 整方块（任何面都算平整）；
 *       伸出时 {@code isStandardFormCube=false}、仅 {@code face == getBackFace(metadata)} 平整；</li>
 *   <li>{@code asv.java:178-180}（moving piston）：仅 {@code face == getBackFace(metadata)}；</li>
 *   <li>{@code arf.java:59-69/150-153}（snow 层，depth = (metadata&amp;7)+1 ∈ 1..8，maxDepth=8）：
 *       {@code depth==1 ? false : face.isBottom() || depth==maxDepth}；</li>
 *   <li>{@code aof.java:296-308}（farmland）、{@code aoc.java:93-104}（enchantment table）：
 *       {@code isStandardFormCube=false}，{@code isFaceFlatAndSolid = face.isBottom()}；</li>
 *   <li>{@code amv}（BlockFalling = 砧台族）、{@code ang}（cactus）：{@code isStandardFormCube=false} 常量。</li>
 * </ul>
 *
 * <p>现代映射的确定性依据：以上族之外没有第二处 {@code isStandardFormCube} 覆写，故「默认 true」在宿主侧等价于
 * 「形状确实占满整格且不透明」——本仓既有的 {@code MiteOpaqueStandardForm}（{@code state.isSolidRender()}）正是
 * 这条等价关系的既有结论（{@code BlockBehaviour.BlockStateBase.isSolidRender()}，
 * {@code reference/mc-26.3-src/.../state/BlockBehaviour.java:660}）。因此：
 * {@code isStandardFormCube} 默认分支取 {@code isSolidRender()}，并把「canonical 为 false、宿主 isSolidRender 为 true」
 * 的族显式列出（slab/stairs/trapdoor/piston/snow/anvil/cactus/farmland/enchanting table）。
 *
 * <p>宿主 API 行号（{@code reference/mc-26.3-src}，均已核对）：
 * {@code SlabBlock.java:30-31}（TYPE/SlabType）、{@code SnowLayerBlock.java:24-28}（LAYERS 1..8/MAX_HEIGHT=8）、
 * {@code StairBlock.java:27-30}（FACING/HALF）、{@code TrapDoorBlock.java:38-42}（OPEN/HALF）、
 * {@code piston/PistonBaseBlock.java:43-44}（EXTENDED）、{@code piston/MovingPistonBlock.java:37-39}（FACING）、
 * {@code Half.BOTTOM/TOP}（{@code state/properties/Half.java:6-7}）、{@code SlabType.TOP/BOTTOM/DOUBLE}。
 */
public final class MiteR196BlockFaces {
	/** 每方块一次的「全部 state 都 solid + standard form cube」缓存（见 isAlwaysSolidStandardFormCube）。 */
	private static final Map<Block, Boolean> ALWAYS_SOLID_STANDARD_FORM_CACHE = new ConcurrentHashMap<>();
	/** 每方块一次的「全部 state 都 standard form cube」缓存（见 isAlwaysStandardFormCube）。 */
	private static final Map<Block, Boolean> ALWAYS_STANDARD_FORM_CACHE = new ConcurrentHashMap<>();

	private MiteR196BlockFaces() {
	}

	/** canonical {@code aqz.isStandardFormCube(metadata)}（默认 true + 覆写族）。 */
	public static boolean isStandardFormCube(BlockState state) {
		if (state.getBlock() instanceof SlabBlock
				|| state.getBlock() instanceof StairBlock
				|| state.getBlock() instanceof TrapDoorBlock
				|| state.getBlock() instanceof FarmlandBlock
				|| state.getBlock() instanceof EnchantingTableBlock
				|| state.getBlock() instanceof SnowLayerBlock
				|| state.getBlock() instanceof AnvilBlock
				|| state.getBlock() instanceof CactusBlock
				|| state.getBlock() instanceof MovingPistonBlock) {
			return false;
		}

		if (state.getBlock() instanceof PistonBaseBlock) {
			// ast.java:491-493: isStandardFormCube = !e(metadata) = 未伸出活塞才是整方块。
			return !state.getValue(PistonBaseBlock.EXTENDED);
		}

		return state.isSolidRender();
	}

	/** canonical {@code aqz.isSolidStandardFormCube(metadata)}（{@code aqz.java:1051-1057}）。 */
	public static boolean isSolidStandardFormCube(BlockState state) {
		return state.isSolidRender() && isStandardFormCube(state);
	}

	/**
	 * <b>非 canonical 口径</b>：canonical 的 {@code isOpaqueStandardFormCube(metadata)} 是未实现的方法
	 * （{@code aqz.java:1013-1017} 直接报错「not supposed to be based on metadata yet」），
	 * 真正被使用的是方块级常量 {@code aqz.t[] = isAlwaysOpaqueStandardFormCube()}（{@code aqz.java:460}）。
	 *
	 * <p>本方法保留为「本 state 是否 solid + 标准形」的便捷代理（等价于
	 * {@link #isSolidStandardFormCube(BlockState)}），仅供需要逐 state 判断的内部调用；
	 * <b>凡 canonical 用 {@code aqz.t[]} 的位置必须改用 {@link #isAlwaysOpaqueStandardFormCube(BlockState)}</b>
	 * （例如爆炸生火 {@code abr.java:267}，已切换）。
	 */
	public static boolean isOpaqueStandardFormCube(BlockState state) {
		return isSolidStandardFormCube(state);
	}

	/** canonical {@code aqz.isFaceFlatAndSolid(metadata, EnumFace)}（{@code aqz.java:1080-1082} + 覆写族）。 */
	public static boolean isFaceFlatAndSolid(BlockState state, Direction face) {
		if (state.getBlock() instanceof SlabBlock) {
			// BlockSlab.java:80-82
			SlabType type = state.getValue(SlabBlock.TYPE);

			if (type == SlabType.DOUBLE) {
				return face == Direction.DOWN;
			}

			return type == SlabType.BOTTOM ? face == Direction.DOWN : face == Direction.UP;
		}

		if (state.getBlock() instanceof StairBlock) {
			// aqp.java:362-383
			Direction facing = state.getValue(StairBlock.FACING);
			boolean upright = state.getValue(StairBlock.HALF) == Half.BOTTOM;
			return face == facing || face == (upright ? Direction.DOWN : Direction.UP);
		}

		if (state.getBlock() instanceof TrapDoorBlock) {
			// ari.java:222-228
			if (face != Direction.UP && face != Direction.DOWN) {
				return false;
			}

			if (state.getValue(TrapDoorBlock.OPEN)) {
				return false;
			}

			return face == (state.getValue(TrapDoorBlock.HALF) == Half.BOTTOM ? Direction.DOWN : Direction.UP);
		}

		if (state.getBlock() instanceof PistonBaseBlock) {
			// ast.java:480-482
			if (!state.getValue(PistonBaseBlock.EXTENDED)) {
				return true;
			}

			return face == state.getValue(PistonBaseBlock.FACING).getOpposite();
		}

		if (state.getBlock() instanceof MovingPistonBlock) {
			// asv.java:178-180
			return face == state.getValue(MovingPistonBlock.FACING).getOpposite();
		}

		if (state.getBlock() instanceof SnowLayerBlock) {
			// arf.java:150-153（depth 与现代 LAYERS 同为 1..8）
			int depth = state.getValue(SnowLayerBlock.LAYERS);
			return depth != 1 && (face == Direction.DOWN || depth == SnowLayerBlock.MAX_HEIGHT);
		}

		if (state.getBlock() instanceof FarmlandBlock || state.getBlock() instanceof EnchantingTableBlock) {
			// aof.java:306-308 / aoc.java:93-95
			return face == Direction.DOWN;
		}

		/*
		 * aqz.java:1080-1082 默认实现 = isAlwaysSolidStandardFormCube() || isSolidStandardFormCube(metadata)。
		 * 宿主没有 metadata 数组，故 always 项由 isAlwaysSolidStandardFormCube(state) 提供（逐 equals 于
		 * 「该方块所有 state 都 solid+standard」），保证默认分支与 canonical 逐项对应，
		 * 而不是只留 isSolidStandardFormCube 的近似。
		 */
		return isSolidStandardFormCube(state) || isAlwaysSolidStandardFormCube(state);
	}

	/** canonical {@code aqz.isTopFlatAndSolid(metadata)}（{@code aqz.java:1493}）。 */
	public static boolean isTopFlatAndSolid(BlockState state) {
		return isFaceFlatAndSolid(state, Direction.UP);
	}

	/** canonical {@code isFaceFlatAndSolid(metadata, BOTTOM)}（蝙蝠挂顶、结构挂载用）。 */
	public static boolean isBottomFlatAndSolid(BlockState state) {
		return isFaceFlatAndSolid(state, Direction.DOWN);
	}

	/**
	 * canonical {@code aqz.isAlwaysSolidStandardFormCube()}（{@code aqz.java:1047-1049}）的宿主投影。
	 *
	 * <p>canonical 该标志是**按方块**（不是按 metadata）的常量，由构造函数遍历 16 个 metadata 求得
	 * （{@code aqz.java:382-411}：{@code is_always_solid} = 全部 metadata 都 isSolid、
	 * {@code is_always_standard_form} = 全部 metadata 都 isStandardFormCube、
	 * {@code is_always_solid_standard_form_cube = is_always_solid && is_always_standard_form}）。
	 *
	 * <p>宿主没有 metadata 数组，故按**同一不变式的现代等价形式**求值：遍历该方块的全部合法 BlockState
	 * （{@code Block.getStateDefinition()}，{@code reference/mc-26.3-src/.../block/Block.java:541}；
	 * {@code StateDefinition.getPossibleStates()}，{@code .../state/StateDefinition.java:143}），
	 * 要求每个 state 都同时满足 {@code isSolidRender()} 与 {@code isStandardFormCube}。26.3 的
	 * 「16 个 metadata」与「property 组合的全集」一一对应，故这是逐式对应而非近似。结果按 {@code Block}
	 * 缓存，每个方块只计算一次。
	 *
	 * <p>读者注意：canonical 另有独立的 {@code aqz.isAlwaysStandardFormCube()}（{@code aqz.java:1027-1029}，
	 * 只管形状不管 solid）；本仓没有单独的 solidity 表，所以这里只提供组合标志——凡 canonical 代码使用
	 * 「always solid standard form cube」的地方（{@code ro.java:163}、{@code aci.java:516}、
	 * {@code abw.java:3228/3240}）都可直接对到本方法。
	 */
	public static boolean isAlwaysSolidStandardFormCube(BlockState state) {
		return ALWAYS_SOLID_STANDARD_FORM_CACHE.computeIfAbsent(state.getBlock(), block -> {
			for (BlockState possible : block.getStateDefinition().getPossibleStates()) {
				if (!possible.isSolidRender() || !isStandardFormCube(possible)) {
					return Boolean.FALSE;
				}
			}

			return Boolean.TRUE;
		});
	}

	/**
	 * canonical {@code aqz.isAlwaysStandardFormCube()}（{@code aqz.java:1027-1029}）的宿主投影：
	 * 该标志是**按方块**的常量，由构造函数遍历 16 个 metadata 求得
	 * （{@code aqz.java:398-402}：全部 metadata 都 {@code isStandardFormCube} 才为真）。
	 * 宿主按同一不变式遍历该方块的全部合法 BlockState 求值，结果按 {@code Block} 缓存。
	 */
	public static boolean isAlwaysStandardFormCube(BlockState state) {
		return ALWAYS_STANDARD_FORM_CACHE.computeIfAbsent(state.getBlock(), block -> {
			for (BlockState possible : block.getStateDefinition().getPossibleStates()) {
				if (!isStandardFormCube(possible)) {
					return Boolean.FALSE;
				}
			}

			return Boolean.TRUE;
		});
	}

	/**
	 * canonical {@code aqz.t[block_id] = isAlwaysOpaqueStandardFormCube()}（{@code aqz.java:460}；
	 * 定义 {@code aqz.java:428-442}）的宿主投影 —— <b>方块级常量，不是 per-state 判定</b>：
	 * <ul>
	 *   <li>树叶（canonical {@code arh}，{@code aqz.java:432-435}）与活塞基座（canonical {@code ast}，
	 *       {@code aqz.java:436-438}）恒 false；</li>
	 *   <li>其余 = {@code isAlwaysStandardFormCube && !neverHidesAdjacentFaces}（{@code aqz.java:440}）；
	 *       后者复用 F-0216 解出的 97 id 集合，
	 *       {@link MiteStructureBlockAdapter#r196NeverHidesAdjacentFaces(BlockState)}。</li>
	 * </ul>
	 *
	 * <p>消费点：{@code abr.java:267}（爆炸生火，{@code if (var7 == 0 && aqz.t[var24] && ... nextInt(3) == 0)}）
	 * 与 {@code aqz.java:2251}。
	 *
	 * <p>注意：canonical 的 per-state 版本 {@code isOpaqueStandardFormCube(metadata)} 是<b>未实现</b>的
	 * （{@code aqz.java:1013-1017} 直接报错「not supposed to be based on metadata yet」），
	 * 因此调用方不得用 {@link #isOpaqueStandardFormCube(BlockState)} 冒充本方法。
	 */
	public static boolean isAlwaysOpaqueStandardFormCube(BlockState state) {
		Block block = state.getBlock();

		// aqz:432-438：树叶与活塞基座恒 false（先于 neverHides 短路，语义同 canonical 的 if/else 链）。
		if (block instanceof LeavesBlock || block instanceof PistonBaseBlock) {
			return false;
		}

		return isAlwaysStandardFormCube(state) && !MiteStructureBlockAdapter.r196NeverHidesAdjacentFaces(state);
	}
}
