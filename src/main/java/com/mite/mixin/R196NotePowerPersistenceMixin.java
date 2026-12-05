package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.Codec;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.Strategy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A482: R196 asl.b(by)/a(by) saves the note but not the boolean power memory.
 * aee -> asp.c creates a new asl, so app.onNeighborBlockChange starts with b=false.
 * Reset only decoded chunk palette entries; encoding and live/network writes retain power.
 */
@Mixin(PalettedContainerFactory.class)
public abstract class R196NotePowerPersistenceMixin {
	@WrapOperation(
			method = "create(Lnet/minecraft/core/RegistryAccess;)Lnet/minecraft/world/level/chunk/PalettedContainerFactory;",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/PalettedContainer;codecRW(Lcom/mojang/serialization/Codec;Lnet/minecraft/world/level/chunk/Strategy;Ljava/lang/Object;)Lcom/mojang/serialization/Codec;"),
			require = 1)
	private static Codec<PalettedContainer<BlockState>> mite$r196ResetLoadedNotePower(
			Codec<BlockState> elementCodec, Strategy<BlockState> strategy, Object defaultState,
			Operation<Codec<PalettedContainer<BlockState>>> original) {
		Codec<BlockState> loadedStateCodec = elementCodec.xmap(
				state -> state.is(Blocks.NOTE_BLOCK) ? state.setValue(NoteBlock.POWERED, false) : state,
				state -> state);
		return original.call(loadedStateCodec, strategy, defaultState);
	}
}
