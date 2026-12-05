package com.mite.mixin;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Set;

/** 访问 {@link BlockEntityType} 的 {@code validBlocks}，用于把 MITE 熔炉接入原版熔炉方块实体。 */
@Mixin(BlockEntityType.class)
public interface BlockEntityTypeAccessor {
	@Accessor("validBlocks")
	Set<Block> mite$getValidBlocks();
}
