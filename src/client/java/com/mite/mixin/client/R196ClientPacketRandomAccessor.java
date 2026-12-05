package com.mite.mixin.client;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** bcw.e:41 maps to the current connection's ClientPacketListener.random, not the world RNG. */
@Mixin(ClientPacketListener.class)
public interface R196ClientPacketRandomAccessor {
    @Accessor("random") RandomSource mite$packetRandom();
}
