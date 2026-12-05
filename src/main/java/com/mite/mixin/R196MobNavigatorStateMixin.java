package com.mite.mixin;

import com.mite.content.MiteNavigatorFlags;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** R196 og.java:12/51/77 owns rf per mob; never hash an entity before host ID assignment. */
@Mixin(Mob.class)
public abstract class R196MobNavigatorStateMixin implements MiteNavigatorFlags.Holder {
    @Unique private MiteNavigatorFlags mite$r196NavigatorFlags;

    @Override
    public MiteNavigatorFlags mite$getR196NavigatorFlags() {
        if (this.mite$r196NavigatorFlags == null) {
            this.mite$r196NavigatorFlags = new MiteNavigatorFlags((Mob) (Object) this);
        }
        return this.mite$r196NavigatorFlags;
    }
}
