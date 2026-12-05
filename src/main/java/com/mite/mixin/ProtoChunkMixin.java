package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 世界生成兜底：在 {@link ProtoChunk#setBlockState} 之前就把「已删方块」替换为空气。
 *
 * <p>必须在 ProtoChunk 层拦截：它内部会**先更新高度图**（{@code state.is(tag)}），
 * 已删方块的 holder 未绑定标签会抛 "Tags not bound"，晚于 LevelChunkSection 的兜底。
 */
@Mixin(ProtoChunk.class)
public class ProtoChunkMixin {
	@ModifyVariable(
			method = "setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Lnet/minecraft/world/level/block/state/BlockState;",
			at = @At("HEAD"),
			argsOnly = true
	)
	private BlockState mite$replaceRemovedBlock(BlockState state) {
		// BuiltInRegistries.BLOCK 是 DefaultedMappedRegistry：其 getKey/getId 在对象不在成员表时会回退返回
		// 默认项 air 的 key/id，因此 getKey(...)==null / getId(...)==-1 永远无法识别已删除方块。
		// getResourceKey 只查 byValue 成员表且不回退默认项，未注册（含已删除）对象返回 empty。
		if (state != null && BuiltInRegistries.BLOCK.getResourceKey(state.getBlock()).isEmpty()) {
			return Blocks.AIR.defaultBlockState();
		}

		return state;
	}
}
