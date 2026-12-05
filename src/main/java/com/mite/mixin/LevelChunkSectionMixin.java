package com.mite.mixin;

import com.mite.MiteMod;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 全局兜底：任何试图放入区块的「已删方块」一律替换为空气。
 *
 * <p>有些后 1.6.4 的地物在**代码里硬编码**放置已删方块（如 BlueIceFeature 放蓝冰），
 * JSON 清洗覆盖不到；这样可保证世界里永远不会出现已删方块，区块也能正常序列化。
 */
@Mixin(LevelChunkSection.class)
public class LevelChunkSectionMixin {
	@Unique
	private static boolean mite$logged;

	@ModifyVariable(
			method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
			at = @At("HEAD"),
			argsOnly = true
	)
	private BlockState mite$replaceRemovedBlock(BlockState state) {
		// BuiltInRegistries.BLOCK 是 DefaultedMappedRegistry：其 getKey/getId 在对象不在成员表时会回退返回
		// 默认项 air 的 key/id，因此 getKey(...)==null / getId(...)==-1 永远无法识别已删除方块。
		// getResourceKey 只查 byValue 成员表且不回退默认项，未注册（含已删除）对象返回 empty。
		if (state != null && BuiltInRegistries.BLOCK.getResourceKey(state.getBlock()).isEmpty()) {
			if (!mite$logged) {
				mite$logged = true;
				MiteMod.LOGGER.warn("[MITE] blocked placement of removed block: {} -> air", state.getBlock());
			}

			return Blocks.AIR.defaultBlockState();
		}

		return state;
	}
}
