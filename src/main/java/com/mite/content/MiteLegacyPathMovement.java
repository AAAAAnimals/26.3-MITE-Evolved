package com.mite.content;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.spider.Spider;

/** Scalar adapter for old-AI path movement, not a replacement AI.
 * R196 on:201-204 writes attribute (then frenzy) to forward, while og:677 disables
 * new AI and of:1822 uses fixed .1 ground acceleration; of:1716-1724 compensates friction.
 */
public final class MiteLegacyPathMovement {
    private MiteLegacyPathMovement() {}

    public static boolean appliesTo(Entity entity) {
        // tg -> tm -> on: only the ordinary Enderman uses tg's chase and its +6.2 forward bonus.
        return entity.getType() == EntityTypes.ENDERMAN || entity instanceof Spider || entity instanceof Silverfish
                || entity instanceof net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
    }

    public static float forward(Mob mob) {
        float forward = (float) mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (MiteFrenzy.isFrenzied(mob)) forward *= 1.2F;
        return forward;
    }

    public static float groundAcceleration(float blockFriction) {
        float friction = blockFriction * 0.91F;
        return 0.1F * (0.16277136F / (friction * friction * friction));
    }
}
