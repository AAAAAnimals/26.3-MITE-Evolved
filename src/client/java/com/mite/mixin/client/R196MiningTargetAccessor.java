package com.mite.mixin.client;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MultiPlayerGameMode.class)
public interface R196MiningTargetAccessor {
    @Invoker("sameDestroyTarget")
    boolean mite$sameDestroyTarget(BlockPos pos);
}
