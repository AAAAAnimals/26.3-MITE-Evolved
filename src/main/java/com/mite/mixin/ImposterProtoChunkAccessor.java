package com.mite.mixin;

import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ImposterProtoChunk.class)
public interface ImposterProtoChunkAccessor {
	@Accessor("wrapped")
	LevelChunk mite$wrapped();
}
