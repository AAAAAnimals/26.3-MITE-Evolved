package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A481: R196 aqz.am uses akc.gold, which falls through asl.a to instrument 0. */
@Mixin(NoteBlock.class)
public class R196GoldNoteInstrumentMixin {
    @Inject(method = "setInstrument(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void mite$goldNoteInstrument(LevelReader level, BlockPos position, BlockState state, CallbackInfoReturnable<BlockState> cir) {
        if (level.getBlockState(position.below()).is(Blocks.GOLD_BLOCK)) {
            cir.setReturnValue(state.setValue(NoteBlock.INSTRUMENT, NoteBlockInstrument.HARP));
        }
    }

    // Normalize the incoming property before the host air-above condition too.
    @ModifyVariable(method = "playNote(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1, allow = 1)
    private BlockState mite$goldNoteGateState(BlockState state, net.minecraft.world.entity.Entity source, BlockState originalState, Level level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(Blocks.GOLD_BLOCK) ? state.setValue(NoteBlock.INSTRUMENT, NoteBlockInstrument.HARP) : state;
    }

    // Existing saved BELL states must also play harp before a neighbour refresh.
    @ModifyVariable(method = "triggerEvent(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;II)Z", at = @At("STORE"), ordinal = 0, require = 1, allow = 1)
    private NoteBlockInstrument mite$goldNotePlayback(NoteBlockInstrument instrument, BlockState state, Level level, BlockPos pos, int b0, int b1) {
        return level.getBlockState(pos.below()).is(Blocks.GOLD_BLOCK) ? NoteBlockInstrument.HARP : instrument;
    }
}
