package com.mite.mixin;

import com.mite.content.MiteMushroomGrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 蘑菇被移除时清除其生长进度，对应 R196 的「growth 存在方块 metadata 上，方块消失即丢失」语义
 * （{@code apj.getGrowth(metadata)=metadata & 3}）。
 *
 * <p>现代蘑菇方块没有该 metadata，进度记在 {@link MiteMushroomGrowth} 的位置映射里；
 * 若不清除，破坏后会在存档中残留。{@code BlockBehaviour.affectNeighborsAfterRemoval} 在方块
 * 被破坏/爆炸/活塞替换时由 {@code ServerLevel}/{@code LevelChunk} 调用，是通用的移除钩子。
 */
@Mixin(LevelChunk.class)
public class MushroomGrowthClearMixin {
	// LevelChunk only calls affectNeighborsAfterRemoval for flag 1 or piston moves.
	// R196 metadata disappears for every successful block replacement, including flag 2.
	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void mite$clearMushroomGrowth(BlockPos pos, BlockState replacement, int flags,
			CallbackInfoReturnable<BlockState> cir) {
		BlockState state = cir.getReturnValue();
		if (state != null && state.getBlock() instanceof MushroomBlock && !replacement.is(state.getBlock())
				&& ((LevelChunk)(Object)this).getLevel() instanceof ServerLevel level) {
			MiteMushroomGrowth growth = level.getDataStorage().get(MiteMushroomGrowth.TYPE);

			if (growth != null) {
				growth.clear(pos);
			}
		}
	}
}
