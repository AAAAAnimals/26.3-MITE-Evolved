package com.mite.mixin;

import com.mite.content.MiteNormalCube;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** of.baseTick -> nn.isSilverfishInsideDamagingOpaqueBlock:1978-1994, eight eye samples. */
@Mixin(Entity.class)
public abstract class R196SilverfishSuffocationMixin {
    @Inject(method = "isInWall", at = @At("HEAD"), cancellable = true)
    private void mite$silverfishOpaqueSamples(CallbackInfoReturnable<Boolean> cir) {
        Entity self=(Entity)(Object)this;
        if (!(self instanceof Silverfish)) return;
        for (int i=0;i<8;i++) {
            float dx=((i>>0)%2-.5F)*self.getBbWidth()*.8F;
            float dy=((i>>1)%2-.5F)*.1F;
            float dz=((i>>2)%2-.5F)*self.getBbWidth()*.8F;
            BlockPos pos=new BlockPos(Mth.floor(self.getX()+dx),Mth.floor(self.getEyeY()+dy),Mth.floor(self.getZ()+dz));
            var state=self.level().getBlockState(pos);
            if (MiteNormalCube.isNormalCube(state,self.level(),pos) && !state.is(Blocks.SAND)
                    && !state.is(Blocks.DIRT) && !state.is(Blocks.GRAVEL) && !state.is(Blocks.SOUL_SAND)) {
                cir.setReturnValue(true);return;
            }
        }
        cir.setReturnValue(false);
    }
}
