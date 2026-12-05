package com.mite.mixin;

import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 {@code bh.a(bf, bl)}（{@code bh.java:55-57}）发送发射器 event 2000 时使用二维编码
 * {@code facing.x + 1 + (facing.z + 1) * 3}；26.3 {@code playDefaultAnimation} 发送
 * {@code Direction.get3DDataValue()}（{@code DefaultDispenseItemBehavior.java:63-65}）。
 *
 * <p>发送端与接收端（客户端 {@code com.mite.mixin.client.R196DispenseSmokeParticlesMixin}）成对修改，
 * 否则二维 payload 会被现代客户端按三维值解码成错误朝向（A-170）。
 */
@Mixin(DefaultDispenseItemBehavior.class)
public abstract class R196DispenseAnimationDataMixin {
    @Redirect(method = "playDefaultAnimation",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Direction;get3DDataValue()I"))
    private static int mite$legacySmokeData(Direction direction) {
        return direction.getStepX() + 1 + (direction.getStepZ() + 1) * 3;
    }
}
