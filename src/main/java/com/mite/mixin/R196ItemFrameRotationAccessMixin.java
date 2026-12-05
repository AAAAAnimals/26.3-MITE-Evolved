package com.mite.mixin;

import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only scope guard for A494; Fixed frames are outside the audited repair. */
@Mixin(ItemFrame.class)
public interface R196ItemFrameRotationAccessMixin {
    @Accessor("fixed")
    boolean mite$r196RotationIsFixed();
}
