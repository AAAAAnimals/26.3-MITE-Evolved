package com.mite.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 最底层兜底：直接写入区块调色板（绕过 setBlockState，如噪声生成器）的「已删方块」也替换为空气，
 * 保证区块里永远不会出现已删方块、序列化不再报 Unregistered holder。
 */
@Mixin(PalettedContainer.class)
public class PalettedContainerMixin {
	/**
	 * 2026-11-11 OPT-04：最近一次确认为「已注册」的方块（世界生成/区块写入大多是同种方块的连续写入）。
	 * 引用写入是原子的；跨线程竞争只会导致多查一次注册表，不影响结果。
	 */
	@org.spongepowered.asm.mixin.Unique
	private static net.minecraft.world.level.block.Block mite$lastRegistered = null;

	@ModifyVariable(
			method = {
					"set(IIILjava/lang/Object;)V",
					"getAndSetUnchecked(IIILjava/lang/Object;)Ljava/lang/Object;"
			},
			at = @At("HEAD"),
			argsOnly = true
	)
	private Object mite$replaceRemovedBlock(Object value) {
		if (!(value instanceof BlockState state)) {
			return value;
		}
		net.minecraft.world.level.block.Block block = state.getBlock();
		if (block == mite$lastRegistered) {
			return value;
		}
		// BuiltInRegistries.BLOCK 是 DefaultedMappedRegistry：其 getKey/getId 在对象不在成员表时会回退返回
		// 默认项 air 的 key/id，因此 getKey(...)==null / getId(...)==-1 永远无法识别已删除方块。
		// getResourceKey 只查 byValue 成员表且不回退默认项，未注册（含已删除）对象返回 empty。
		if (BuiltInRegistries.BLOCK.getResourceKey(block).isEmpty()) {
			return Blocks.AIR.defaultBlockState();
		}
		mite$lastRegistered = block;
		return value;
	}
}
