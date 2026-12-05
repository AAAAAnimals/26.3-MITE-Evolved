package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Original state retained through all modern Block.dropResources overloads. */
public record MiteBlockDropState(Object level, BlockPos pos, BlockState state) {}
