package com.mite.mixin;

import com.mite.content.MiteR196ReceivedPlayerMotion;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** R196 jv:60-61. New object defaults to positive zero; no save/copy/reset hooks. */
@Mixin(ServerPlayer.class)
public abstract class R196ReceivedPlayerMotionMixin implements MiteR196ReceivedPlayerMotion {
    @Unique private double mite$r196ReceivedMotionX;
    @Unique private double mite$r196ReceivedMotionZ;

    @Override
    public double mite$r196ReceivedMotionX() { return this.mite$r196ReceivedMotionX; }

    @Override
    public double mite$r196ReceivedMotionZ() { return this.mite$r196ReceivedMotionZ; }

    @Override
    public void mite$r196ReceiveMotion(double x, double z) {
        this.mite$r196ReceivedMotionX = x;
        this.mite$r196ReceivedMotionZ = z;
    }
}
