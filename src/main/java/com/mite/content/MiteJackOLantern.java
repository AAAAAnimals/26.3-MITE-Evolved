package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * MITE R120.3：南瓜灯（点亮南瓜）被水淹没时熄灭的共享逻辑。
 *
 * <p>出处：{@code apy.checkForFlooding}（apy.java:169-195）——点亮南瓜灯四向（不含斜角）或上方有流体时，
 * 调度 {@code EnumBlockOperation.pumpkin_lantern_flooded} 于 10 tick 后执行；{@code BlockOperation.java:32-37}
 * 在仍为点亮南瓜灯时掉落火把（{@code aqz.av}）并替换为熄灭南瓜（{@code aqz.bf}，同朝向），播放 {@code random.pop}。
 *
 * <p>现代映射：{@code minecraft:jack_o_lantern} → {@code minecraft:carved_pumpkin}（保留朝向）+ 掉落火把。
 */
public final class MiteJackOLantern {
	private MiteJackOLantern() {
	}

	/** 若点亮南瓜灯被淹没，调度 10 tick 后的熄灭（apy.java:192-194）。 */
	public static void scheduleIfFlooded(BlockState state, Level level, BlockPos pos) {
		if (level instanceof ServerLevel serverLevel && isLit(state) && isFlooded(serverLevel, pos)) {
			MiteBlockOperationQueue.add(serverLevel, MiteBlockOperationQueue.Type.pumpkin_lantern_flooded,
					pos.getX(), pos.getY(), pos.getZ(), serverLevel.getGameTime() + 10L, false);
		}
	}

	private static boolean isLit(BlockState state) {
		return state.is(Blocks.JACK_O_LANTERN) || state.is(MiteBlocks.R196_LIT_DIRECTIONAL_PUMPKIN);
	}

	/** 调度到期：仍为点亮南瓜灯即熄灭（BlockOperation.java:32-37，**不**再检查水是否还在）。 */
	public static void extinguishIfFlooded(BlockState state, ServerLevel level, BlockPos pos) {
		if (!isLit(state)) {
			return;
		}

		Block.popResource(level, pos, new ItemStack(Items.TORCH));

		BlockState carved = state.is(MiteBlocks.R196_LIT_DIRECTIONAL_PUMPKIN)
				? MiteBlocks.R196_DIRECTIONAL_PUMPKIN.defaultBlockState() : Blocks.CARVED_PUMPKIN.defaultBlockState();

		if (state.hasProperty(CarvedPumpkinBlock.FACING) && carved.hasProperty(CarvedPumpkinBlock.FACING)) {
			carved = carved.setValue(CarvedPumpkinBlock.FACING, state.getValue(CarvedPumpkinBlock.FACING));
		}

		level.setBlock(pos, carved, 3);
		// BlockOperation.java:36：random.pop 音高 ((randA - randB) * 0.7F + 1.0F) * 2.0F。
		level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.05F,
				((level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.7F + 1.0F) * 2.0F);
	}

	/** apy.java:173-190：四向（不含斜角）或上方为**液体方块**即视为被淹没。 */
	public static boolean isFlooded(BlockGetter level, BlockPos pos) {
		return isFluid(level, pos.north()) || isFluid(level, pos.south())
				|| isFluid(level, pos.east()) || isFluid(level, pos.west())
				|| isFluid(level, pos.above());
	}

	/**
	 * R196 {@code apy.java:176-188} 判断邻接/上方方块是否 {@code instanceof apc}（液体方块体系，
	 * {@code aqz:42-45} 水与岩浆都属该体系）。现代等价：方块为 {@link LiquidBlock}（{@code Blocks.WATER}/{@code Blocks.LAVA}）。
	 *
	 * <p>不含「含水方块（waterlogged）」：R196 的 {@code apc} 是**流体方块本身**，1.6.4 没有含水固体方块，
	 * 因此这里用 {@code instanceof LiquidBlock} 而非 {@code getFluidState().isEmpty()}，避免无依据扩大原版范围。
	 */
	private static boolean isFluid(BlockGetter level, BlockPos pos) {
		return level.getBlockState(pos).getBlock() instanceof LiquidBlock;
	}
}
