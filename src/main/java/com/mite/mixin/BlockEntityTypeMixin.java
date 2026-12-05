package com.mite.mixin;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.HashSet;
import java.util.Set;

/** 让 {@link BlockEntityType} 的 {@code validBlocks} 变为可变集合，以便追加 MITE 熔炉。 */
@Mixin(BlockEntityType.class)
public class BlockEntityTypeMixin {
	@ModifyVariable(method = "<init>", require = 0, at = @At("HEAD"), argsOnly = true)
	private static Set<Block> mite$mutableValidBlocks(Set<Block> original) {
		return new HashSet<>(original);
	}
}
