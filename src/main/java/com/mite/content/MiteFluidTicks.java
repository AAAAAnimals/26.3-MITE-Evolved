package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * 生成期流体标记：现代只在**生成期被标记 post-processing** 的流体会被
 * {@code LevelChunk.postProcessGeneration}（{@code ChunkMap:684}）tick 而流动
 * （vanilla {@code NoiseBasedChunkGenerator:312-313}）。本模组多处经 {@code setBlock} 放置水/岩浆，
 * 必须在放置后调用 {@link #mark}，否则生成的流体静止不动。
 *
 * <p>另：canonical {@code afw.generate:51-54} 在成功放置泉源后**立即**调用一次
 * {@code aqz.s[id].updateTick(...)}，首轮横向流写在同一次装饰调用内就落到世界上；现代
 * {@code WorldGenRegion} 期无法安全调用 {@code FluidState.tick(ServerLevel,...)}（见
 * {@link #springFirstUpdate}），故由本类按 canonical 的等价结果直接写入（FIX-A01-012）。
 */
public final class MiteFluidTicks {
	private MiteFluidTicks() { }

	public static void mark(WorldGenLevel level, BlockPos pos, BlockState state) {
		if (state != null && !state.getFluidState().isEmpty()) {
			level.getChunk(pos.getX() >> 4, pos.getZ() >> 4).markPosForPostProcessing(pos);
		}
	}

	/**
	 * canonical {@code afw.generate:51-54} 的**立即首轮流体更新**：
	 * <pre>world.f(x, y, z, id, 0, 2);                       // 放置泉源（端口已在 spring() 完成）
	 * aqz.s[id].updateTick(world, x, y, z, par2Random);   // 同一次装饰调用内立即 tick</pre>
	 *
	 * <p><b>为什么不是"调用原版流体 tick"</b>：现代 {@code FluidState.tick}/{@code FlowingFluid.tick}/
	 * {@code spread} 的形参是 {@code ServerLevel}（{@code FluidState.java:90}、
	 * {@code FlowingFluid.java:427-444,116}），而世界生成期是 {@code WorldGenRegion}/{@code ProtoChunk}；
	 * 强行 cast 会取到另一套 chunk 实例并触发区块加载，既不等价也不安全。故按 canonical 的**确定结果**
	 * 直接写入首轮流格。
	 *
	 * <p><b>等价性推导</b>（{@code apd.updateTick:47-158}，前提由 {@code afw.generate:5-49} 保证：
	 * 上、下皆为石；同层严格 3 石 + 1 空气）：
	 * <ol>
	 * <li>{@code handleFreefall}（{@code apd:27-44}）要求下方为空气 ⇒ 恒 false。</li>
	 * <li>泉源深度 {@code l_ == 0}（{@code apd:53}），{@code var6 == 0} ⇒ 走 {@code apd:111-114}
	 *     {@code k()}：把流动水(8)/流动岩浆(10) 换成同 meta 的静止水(9)/静止岩浆(11)，flags 2。
	 *     端口放置的 {@code Blocks.WATER}/{@code Blocks.LAVA}（LEVEL=0）本身就是源，**无需再写**。</li>
	 * <li>{@code apd:116} {@code o(下方)} 为 false（石挡流体）⇒ 进入 {@code apd:130-156} 横向分支；
	 *     {@code var6 == 0} 满足该分支条件。</li>
	 * <li>{@code m():223-266} 给出代价最小的方向集合，{@code var11 = var6 + var7}（水 1；
	 *     岩浆非下界 2、下界 1，见 {@code apd:54-57} 与 {@code aei:45} {@code f == is_nether}）。</li>
	 * <li>{@code e():161-180} 的写入入口受 {@code o()} 过滤（材质非本流体、非岩浆、且不挡流体）；
	 *     同层其余 3 侧皆为石 ⇒ {@code o()} 为 false ⇒ **唯一可写格就是那一个空气侧**，
	 *     即使 {@code m()} 把多向都算成最小代价，结果仍唯一。</li>
	 * <li>{@code e():173-176}：水且目标**下方**为 mantleOrCore ⇒ 只放蒸汽特效，不放置流体。</li>
	 * </ol>
	 * ⇒ 首轮可见结果 = 同层空气格变为流动液，meta 见上；源块不变。首轮不消耗 {@code Random}
	 * （{@code random.nextInt(4)} 只在 {@code apd:90} 的 {@code var6 > 0} 分支内，源走不到）
	 * ⇒ 本方法**不触碰随机序列**，也不改动候选顺序。
	 *
	 * <p>写入用 flags 3：与 {@code apd:178} {@code world.f(x,y,z,this.cF,par5,3)} 一致；并在写入后
	 * {@link #mark} 该格，让现代引擎在 post-processing 继续这一格的流动（canonical 的 flags 3
	 * 同样会给该格排下一 tick，见 {@code apd:290-293}）。
	 *
	 * @param level  生成期世界（{@code WorldGenRegion}）
	 * @param pos    泉源位置（{@code spring()} 已成功 {@code setBlock} 之后）
	 * @param liquid {@code Blocks.WATER} 或 {@code Blocks.LAVA}
	 */
	public static void springFirstUpdate(WorldGenLevel level, BlockPos pos, Block liquid) {
		BlockState here = level.getBlockState(pos);
		FluidState fluid = here.getFluidState();
		if (fluid.isEmpty() || !fluid.isSource()) return; // 只处理刚落下的泉源
		boolean water = liquid == Blocks.WATER;
		if (water ? !here.is(Blocks.WATER) : !here.is(Blocks.LAVA)) return;
		// afw:5-15 前置（复核对，状态自 spring() 起未变）
		if (!level.getBlockState(pos.above()).is(Blocks.STONE) || !level.getBlockState(pos.below()).is(Blocks.STONE)) return;
		// afw:17-51：同层严格 stone==3 && air==1
		int stone = 0;
		Direction air = null;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockState side = level.getBlockState(pos.relative(d));
			if (side.is(Blocks.STONE)) {
				stone++;
			} else if (side.isAir() && air == null) {
				air = d;
			}
		}
		if (stone != 3 || air == null) return;
		BlockPos target = pos.relative(air);
		if (!level.getBlockState(target).isAir()) return; // apd:162 o() 可写侧
		if (water && isMantleOrCore(level.getBlockState(target.below()))) return; // apd:173-176：蒸汽，不放置
		int amount = water ? 1 : (level.getLevel().dimension() == Level.NETHER ? 1 : 2); // apd:54-57
		BlockState flowing = liquid.defaultBlockState().setValue(LiquidBlock.LEVEL, amount);
		level.setBlock(target, flowing, 3);
		mark(level, target, flowing);
	}

	/** canonical {@code aqz.mantleOrCore}；端口拆为 {@link MiteBlocks#MANTLE}/{@link MiteBlocks#CORE}。 */
	private static boolean isMantleOrCore(BlockState state) {
		return state.is(MiteBlocks.MANTLE) || state.is(MiteBlocks.CORE);
	}
}
