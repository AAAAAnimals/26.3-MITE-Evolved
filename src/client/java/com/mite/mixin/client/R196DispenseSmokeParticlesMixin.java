package com.mite.mixin.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelEventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 客户端 event 2000 烟粒子（legacy {@code bfl.java:2316-2332}，26.3 对应
 * {@code LevelEventHandler.shootParticles}）。
 *
 * <p>canonical 解码为二维：{@code nx = data % 3 - 1}、{@code nz = data / 3 % 3 - 1}（Y 恒为 0）。随后 10 次：
 * {@code pow = nextDouble*0.2+0.01} → x/z 各一次 {@code nextDouble}（x 的随机项乘 nz、z 的乘 nx）+ 0.01*n，
 * y 固定 {@code (nextDouble-0.5)*0.5}（即方块中心 ±0.25，不随法线移动）→ vx/vz 为 {@code n*pow + gaussian*0.01}、
 * vy 为 {@code -0.03 + gaussian*0.01}。随机调用顺序与次数（7 次/粒子）保持 canonical。
 */
@Mixin(LevelEventHandler.class)
public abstract class R196DispenseSmokeParticlesMixin {
    @Shadow @Final private ClientLevel level;

    @Inject(method = "levelEvent", at = @At("HEAD"), cancellable = true)
    private void mite$legacySmoke(int eventType, BlockPos pos, int data, CallbackInfo ci) {
        if (eventType != 2000) return;

        RandomSource random = this.level.getRandom();
        int nx = data % 3 - 1;
        int nz = data / 3 % 3 - 1;
        double baseX = pos.getX() + nx * 0.6 + 0.5;
        double baseY = pos.getY() + 0.5;
        double baseZ = pos.getZ() + nz * 0.6 + 0.5;

        for (int i = 0; i < 10; i++) {
            double pow = random.nextDouble() * 0.2 + 0.01;
            double x = baseX + nx * 0.01 + (random.nextDouble() - 0.5) * nz * 0.5;
            double y = baseY + (random.nextDouble() - 0.5) * 0.5;
            double z = baseZ + nz * 0.01 + (random.nextDouble() - 0.5) * nx * 0.5;
            double vx = nx * pow + random.nextGaussian() * 0.01;
            double vy = -0.03 + random.nextGaussian() * 0.01;
            double vz = nz * pow + random.nextGaussian() * 0.01;
            this.level.addParticle(ParticleTypes.SMOKE, x, y, z, vx, vy, vz);
        }
        ci.cancel();
    }
}
