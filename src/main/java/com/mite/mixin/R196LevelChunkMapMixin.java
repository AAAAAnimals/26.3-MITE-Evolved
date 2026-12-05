package com.mite.mixin;

import com.mite.world.map.MiteWorldMapHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@code adr.java:957}：{@code Chunk.setBlockIDWithMetadata} 成功（返回 true）后
 * {@code this.e.markWorldMapPixelDirty(var12, var13)}（{@code this.e} = 世界）——
 * 世界侧 {@code js.java:1517-1521} 再转发给 {@code WorldMap.markPixelDirty}
 * （{@code WorldMap.java:66-71}，只清 biome 字节的 128 位），让下一次 {@code addSurvey} 重新采样该 XZ。
 *
 * <p>现代对应点：{@code LevelChunk.setBlockState}（{@code LevelChunk.java:269}）返回值非 null
 * 表示旧方块存在（R196 的"设置成功"）。
 */
@Mixin(LevelChunk.class)
public abstract class R196LevelChunkMapMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void mite$markWorldMapPixelDirty(final net.minecraft.core.BlockPos pos, final BlockState state,
            final int flags, final CallbackInfoReturnable<BlockState> cir) {
        if (cir.getReturnValue() == null) {
            return;
        }
        final Level level = ((LevelChunk) (Object) this).getLevel();
        if (level instanceof final ServerLevel serverLevel) {
            MiteWorldMapHolder.markPixelDirty(serverLevel, pos.getX(), pos.getZ());
        }
    }
}
