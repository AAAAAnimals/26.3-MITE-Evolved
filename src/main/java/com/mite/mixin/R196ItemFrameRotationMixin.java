package com.mite.mixin;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * A494: canonical od.onEntityRightClicked -> c(i() + 1), od.c writes par1 % 4.
 * Only the audited ordinary horizontal, non-map, non-Fixed interaction is adapted.
 * The general setter, persistence, comparator and damage paths are not replaced.
 */
@Mixin(ItemFrame.class)
public abstract class R196ItemFrameRotationMixin {
    @Shadow private boolean fixed;

    @ModifyArg(
            method = "interact(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/InteractionResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/ItemFrame;setRotation(I)V"),
            index = 0, require = 1, allow = 1
    )
    private int mite$r196FourStepRotation(int rotation) {
        ItemFrame self = (ItemFrame) (Object) this;
        if (self.getType() == EntityTypes.ITEM_FRAME
                && self.getDirection().getAxis().isHorizontal()
                && !this.fixed && !self.hasFramedMap()) {
            return rotation % 4;
        }
        return rotation;
    }
}
