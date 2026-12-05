package com.mite.content;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** R196 nn:3100-3119. Each horizontal component independently chooses its source. */
public final class MiteR196Prediction {
    private MiteR196Prediction() {}

    public static double predictedX(Entity entity, float lead) {
        if (entity instanceof ServerPlayer player) {
            double motion = ((MiteR196ReceivedPlayerMotion) player).mite$r196ReceivedMotionX();
            if (Math.abs(motion) <= 1.0) {
                return entity.getX() + motion * lead;
            }
        }
        return entity.getX() + entity.getDeltaMovement().x * lead;
    }

    public static double predictedZ(Entity entity, float lead) {
        if (entity instanceof ServerPlayer player) {
            double motion = ((MiteR196ReceivedPlayerMotion) player).mite$r196ReceivedMotionZ();
            if (Math.abs(motion) <= 1.0) {
                return entity.getZ() + motion * lead;
            }
        }
        return entity.getZ() + entity.getDeltaMovement().z * lead;
    }
}
