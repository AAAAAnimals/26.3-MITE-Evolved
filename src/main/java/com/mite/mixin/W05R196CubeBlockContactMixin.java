package com.mite.mixin;

import com.mite.content.MiteBlockDissolve;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** nn.D:1243-1268 contact traversal, integrated at the host block-contact phase.
 * Deliberately avoids the swept-block lambda and delayed InsideBlockEffectApplier callbacks.
 */
@Mixin(Entity.class)
public abstract class W05R196CubeBlockContactMixin {
    @Inject(method = "checkInsideBlocks(Ljava/util/List;Lnet/minecraft/world/entity/InsideBlockEffectApplier$StepBasedCollector;)V", at = @At("HEAD"))
    private void mite$r196CubeBlockContacts(List<?> movements,
            InsideBlockEffectApplier.StepBasedCollector collector, CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if (!(entity instanceof AbstractCubeMob cube) || entity.level().isClientSide()
                || entity.isRemoved() || entity.noPhysics) return;
        var box = entity.getBoundingBox();
        int minX = Mth.floor(box.minX + 0.001D);
        int minY = Mth.floor(box.minY + 0.001D);
        int minZ = Mth.floor(box.minZ + 0.001D);
        int maxX = Mth.floor(box.maxX - 0.001D);
        int maxY = Mth.floor(box.maxY - 0.001D);
        int maxZ = Mth.floor(box.maxZ - 0.001D);
        // canonical nn.D:1250 `if (var2 <= 255 && var5 >= 0)` = 只在世界竖直范围内遍历
        // （MITE 世界 0..255；26.3 世界为 minY..maxY，按宿主高度等价改写）
        if (minY > entity.level().getMaxY() || maxY < entity.level().getMinY()) return;
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!entity.level().getBlockState(pos).isAir()) {
                        MiteBlockDissolve.onBlockContact(cube, pos);
                    }
                }
            }
        }
    }
}
