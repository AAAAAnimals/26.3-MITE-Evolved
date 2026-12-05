package com.mite.mixin;

import com.mite.content.MiteFallingPhysics;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE R196 在区块生成/装饰期把 {@code BlockFalling.fallInstantly} 置真
 * （aet.java:452 置位、:529 复位；aep.java:323,413 同理），使沙砾在世界生成期
 * 逐格瞬间落位而不是生成下落实体（BlockFalling.java:38-50）。
 */
@Mixin(ChunkGenerator.class)
public abstract class R196WorldgenFallingMixin {
    @Inject(method = "applyBiomeDecoration", at = @At("HEAD"))
    private void mite$beginInstantFalling(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager, CallbackInfo ci) {
        MiteFallingPhysics.beginInstant();
    }

    @Inject(method = "applyBiomeDecoration", at = @At("RETURN"))
    private void mite$endInstantFalling(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager, CallbackInfo ci) {
        MiteFallingPhysics.endInstant();
    }
}