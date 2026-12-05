package com.mite.mixin;

import com.mite.content.MiteUnderminable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** nn.move:1204-1206: undermining also runs below the footstep distance threshold. */
@Mixin(Entity.class)
public abstract class R196UndermineMovementMixin {
    @Inject(method = "applyMovementEmissionAndPlaySound", at = @At("TAIL"))
    private void mite$undermineBetweenFootsteps(Entity.MovementEmission emission, Vec3 movement,
            BlockPos effectPos, BlockState state, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self.level() instanceof ServerLevel level && !self.isSteppingCarefully()
                && !self.isPassenger() && MiteUnderminable.isUnderminable(state)) {
            MiteUnderminable.undermine(level, effectPos);
        }
    }
}
