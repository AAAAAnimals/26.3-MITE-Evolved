package com.mite.content;

import com.mite.content.MitePendingSandFalls;
import com.mite.content.MiteBlocks;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.EmptyLevelChunk;

/** R196 adr pending sand operations; shared ordinary class, never a loadable mixin. */
public final class MitePendingSandFallOperations {
	private MitePendingSandFallOperations() {}
	/**
	 * canonical {@code js:961 adr.performPendingSandFallsIfPossible()} 的**可外部调用**入口。
	 *
	 * <p>R196 在 chunk tick 里由 {@code js.g()} 直接调用（世界自身的 chunk 循环）；
	 * 端口由 {@code R196WeatherMixin} 的 canonical chunk 链按同一位置（skylight 之后、thunder 之前）调用本方法，
	 * 同时保留 {@code tickChunk} HEAD 注入作为兜底（两处都调用是幂等的：处理后 attachment 即被移除）。
	 */
	public static void perform(ServerLevel level, LevelChunk chunk) {
		AttachmentTarget target = (AttachmentTarget) chunk;
		List<Integer> pairs = target.getAttached(MitePendingSandFalls.TYPE);
		if (pairs == null) return;
		int cx = chunk.getPos().x(), cz = chunk.getPos().z();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				// adr.doAllNeighborsExist(1, false, false): exclude self and
				// reject missing/dummy chunks, not ordinary all-air chunks.
				if (dx == 0 && dz == 0) continue;
				LevelChunk neighbor = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
				if (neighbor == null || neighbor instanceof EmptyLevelChunk) return;
			}
		}
		for (Map.Entry<Integer, Integer> entry : MitePendingSandFalls.decode(pairs).entrySet()) {
			int index = entry.getKey(), y = entry.getValue();
			int x = cx * 16 + index % 16, z = cz * 16 + index / 16;
			if (!level.getBlockState(new BlockPos(x, y, z)).is(Blocks.SAND)) continue;
			int count = 1;
			while (level.getBlockState(new BlockPos(x, y + count, z)).is(Blocks.SAND)) count++;
			int maxY = y + count - 1, aboveY = maxY;
			boolean deadBush = false;
			while (true) {
				BlockPos above = new BlockPos(x, ++aboveY, z);
				BlockState state = level.getBlockState(above);
				if (state.isAir()) break;
				// adr:2185: isAlwaysLegal() || isLegalOn(metadata, null, 0) ⇒ 保留并停止上溯。
				// 判据取证：aqz.isLegalOn:1520-1522 默认 return true ⇒「恒合法」与「默认契约」等价，
				// 只有覆写 isLegalOn 且「下方为 null」判 false 的类会被移除（adr:2189）。
				if (mite$legalWithoutSupport(state)) break;
				// adr:2189 writes directly to the chunk, then abw.j marks it
				// for clients; no neighbour notification/shape cascade here.
				// 26.3 Level.setBlock:238-255: 2 sends, 16 suppresses shapes.
				level.setBlock(above, Blocks.AIR.defaultBlockState(), 2 | 16);
				// adr:2191-2194: aqz.ad（ant 枯木/枯木丛，含 witherwood metadata 1）。
				if (state.is(Blocks.DEAD_BUSH) || state.is(MiteBlocks.WITHERWOOD)) {
					deadBush = true;
					break;
				}
			}
			while (level.getBlockState(new BlockPos(x, y - 1, z)).isAir()) y--;
			int bushY = deadBush ? y + count : 0;
			y--;
			while (++y <= maxY) {
				count--;
				level.setBlock(new BlockPos(x, y, z), (count < 0 ? Blocks.AIR : Blocks.SAND).defaultBlockState(), 3);
			}
			if (deadBush) level.setBlock(new BlockPos(x, bushY, z), Blocks.DEAD_BUSH.defaultBlockState(), 3);
		}
		target.removeAttached(MitePendingSandFalls.TYPE);
	}

	/**
	 * canonical {@code adr:2184-2187} 的无支撑合法性判据：
	 * {@code block.isAlwaysLegal() || block.isLegalOn(metadata, null, 0)} ⇒ 保留（true）。
	 *
	 * <p>取证：{@code aqz.isLegalOn:1520-1522} **默认 `return true`**（守卫断言其字面），且
	 * {@code BlockConstants.always_legal} 与默认分支等价 ⇒ 判据完全由「是否覆写 {@code isLegalOn} 且
	 * 下方为 null 时返回 false」决定。全库逐字扫描仅 **22** 个类覆写 {@code isLegalOn}；本方法把其中
	 * null ⇒ false 的类全部列出（见 {@link #mite$removedWithoutSupport}），其余一律 true。
	 */
	private static boolean mite$legalWithoutSupport(BlockState state) {
		return !mite$removedWithoutSupport(state);
	}

	/**
	 * 「覆写 {@code isLegalOn} 且下方为 null 判 false」⇒ canonical {@code adr:2189} 会移除该方块。
	 * 逐类 canonical 证据（方括号内为 R196 legacy id）：
	 * <ul>
	 *   <li>{@code BlockPlant:49-51} 草/蕨/花、{@code anr:48-50} 作物、{@code aqq:42-44} 茎、
	 *       {@code aoj:107-109} 花盆、{@code apj:124-135} 蘑菇、{@code ang:117-119} 仙人掌[81]、
	 *       {@code aqe:83-85} 甘蔗[83]、{@code ant:20-22} 枯木/枯木丛、{@code arf:49-52} 薄雪层[78]；</li>
	 *   <li>{@code amx:36-37} 压力板[70/72/147/148]、{@code amy:40-41} 铁轨[27/28/66/157]、
	 *       {@code anv:13-14} 中继器/比较器[93/94/149/150]、{@code anb:140-141} 床[26]、
	 *       {@code anh:98-99} 蛋糕[92]、{@code aqb:40-41} 红石线[55]、{@code apl:25-26} 地狱疣[115]、
	 *       {@code aro:41-42} 睡莲[111]（{@code apc.isFullWaterBlock(null,0,false)=false}）、
	 *       {@code aru:47-48} 地毯[171]；</li>
	 *   <li>{@code anz:319-325} 门：**仅上半部**（下半部走 {@code super.isLegalOn} 默认 true ⇒ 保留）；</li>
	 *   <li>{@code arl:58-59} 绊线[132]：**raised（现代 {@code ATTACHED=true}）⇒ 保留**，否则移除；</li>
	 *   <li>{@code BlockMounted:60-63}：仅**顶面挂载**态为 false —— {@code arg:33-52}/{@code apn} 火把
	 *       metadata 5 = TOP（现代站立火把/站立红石火把）、{@code aqj:70-73} 站立告示牌、
	 *       {@code apb:46-63} 拉杆 orientation 5/6 = TOP（现代 {@code FACE=FLOOR}）、
	 *       {@code aqk:45-46} 头颅 metadata 1 = TOP；侧/底挂载（墙火把、墙告示牌、梯子 {@code aoy}、
	 *       可可豆 {@code anm}、绊线钩 {@code ark}、活板门 {@code ari:129-137}、BOTTOM 拉杆）⇒ 保留。</li>
	 * </ul>
	 */
	private static boolean mite$removedWithoutSupport(BlockState state) {
		Block block = state.getBlock();
		// arf:49-52：满 8 层雪委托 aqz 默认（恒合法）⇒ 保留；薄雪层需支撑 ⇒ 移除。
		if (block == Blocks.SNOW) return state.getValue(SnowLayerBlock.LAYERS) != 8;
		if (block == Blocks.CAKE) return true;                                // anh[92]
		if (block == Blocks.LILY_PAD) return true;                            // aro[111]
		if (block == Blocks.NETHER_WART) return true;                         // apl[115]
		if (block == Blocks.REDSTONE_WIRE) return true;                       // aqb[55]
		if (block == Blocks.DEAD_BUSH || block == MiteBlocks.WITHERWOOD) return true;  // ant
		if (block == Blocks.CACTUS) return true;                              // ang[81]
		if (block == Blocks.SUGAR_CANE) return true;                          // aqe[83]
		if (block == Blocks.WHEAT || block == Blocks.CARROTS || block == Blocks.POTATOES
				|| block == MiteBlocks.ONIONS) return true;                   // anr（作物）
		if (block == Blocks.MELON_STEM || block == Blocks.PUMPKIN_STEM
				|| block == Blocks.ATTACHED_MELON_STEM || block == Blocks.ATTACHED_PUMPKIN_STEM) {
			return true;                                                      // aqq（茎）
		}
		if (block == Blocks.FLOWER_POT) return true;                          // aoj[140]
		if (block == Blocks.BROWN_MUSHROOM || block == Blocks.RED_MUSHROOM) return true;  // apj
		if (block == Blocks.SHORT_GRASS || block == Blocks.FERN || mite$isR196Flower(state)) return true;  // BlockPlant
		// ---- 类族映射（canonical 一个类覆盖一族）----
		if (block instanceof BedBlock) return true;                            // anb[26]
		if (block instanceof DoorBlock) {                                      // anz[64/71/208-212/253]
			return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER;
		}
		if (block instanceof CarpetBlock) return true;                         // aru[171]
		if (block instanceof TripWireBlock) {                                  // arl[132]
			return !state.getValue(TripWireBlock.ATTACHED);
		}
		if (block instanceof BasePressurePlateBlock) return true;              // amx[70/72/147/148]
		if (block instanceof BaseRailBlock) return true;                       // amy[27/28/66/157]
		if (block instanceof DiodeBlock) return true;                          // anv[93/94/149/150]
		if (block instanceof LeverBlock) {                                     // apb[69]
			return state.getValue(LeverBlock.FACE) == AttachFace.FLOOR;
		}
		if (block instanceof SkullBlock) return true;                          // aqk[144] metadata 1 = TOP
		if (block instanceof StandingSignBlock) return true;                   // aqj[63]
		// 侧/底挂载 ⇒ BlockMounted.isLegalOn 为 true ⇒ 保留。
		if (block instanceof WallSkullBlock || block instanceof WallSignBlock
				|| block instanceof WallTorchBlock || block instanceof RedstoneWallTorchBlock) {
			return false;
		}
		if (block instanceof BaseTorchBlock) return true;                      // arg[50]/apn[75/76] metadata 5 = TOP
		return false;
	}

	/**
	 * R196 {@code BlockFlowerMulti}（{@code aqz.aj}(38)）/ {@code aqz.ai}(37) 在端口的忠实载体 = 7 个 {@code mite:flower_*}。
	 * 其 {@code BlockPlant.isLegalOn:49-51} 在「下方为 null」时 false ⇒ {@code adr:2185} 会移除；本方法让分支落入移除。
	 * 2026-10-15（GM §3「一律移除」）：vanilla 花 id 已移除 ⇒ 只认 {@code mite:flower_*}。
	 */
	private static boolean mite$isR196Flower(BlockState state) {
		net.minecraft.resources.Identifier key =
				net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return key.getNamespace().equals("mite") && key.getPath().startsWith("flower_");
	}
}
