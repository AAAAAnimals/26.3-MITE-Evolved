package com.mite.mixin;

import com.mite.world.map.MiteWorldMapHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 玩家走动时的世界地图测绘（{@code jv.java:720-729}，{@code EntityPlayer.onUpdate}）。
 *
 * <pre>
 * if (this.ac &gt;= 60 &amp;&amp; (this.ac == 60
 *         || abw.getDistanceSqFromDeltas(this.u - this.pos_x_at_last_world_map_update, 0.0,
 *                                        this.w - this.pos_z_at_last_world_map_update) &gt; 16.0)
 *         &amp;&amp; !this.isZevimrgvInTournament()) {
 *     this.pos_x_at_last_world_map_update = this.u;
 *     this.pos_z_at_last_world_map_update = this.w;
 *     world.addWorldMapSurvey(this.getBlockPosX(), this.getBlockPosZ(), 16, false);
 * }
 * </pre>
 *
 * <p>{@code this.ac} = 存活 tick 数 ⇒ 端口用 {@link ServerPlayer#tickCount}。
 * {@code getDistanceSqFromDeltas} 是平方距离 ⇒ 16.0 即移动超过 4 格。锦标赛判定在端口不存在
 * （见 {@code MiteMappingConfig} 注释），因此省略。
 */
@Mixin(ServerPlayer.class)
public abstract class R196PlayerMapSurveyMixin {
    @Unique
    private double mite$lastSurveyX;

    @Unique
    private double mite$lastSurveyZ;

    @Inject(method = "tick", at = @At("HEAD"))
    private void mite$worldMapSurvey(final CallbackInfo ci) {
        final ServerPlayer self = (ServerPlayer) (Object) this;
        final int ticksExisted = self.tickCount;                        // this.ac
        if (ticksExisted < 60) {
            return;
        }
        if (ticksExisted != 60) {                                       // this.ac == 60
            final double dx = self.getX() - this.mite$lastSurveyX;      // this.u - pos_x_at_last_world_map_update
            final double dz = self.getZ() - this.mite$lastSurveyZ;      // this.w - pos_z_at_last_world_map_update
            if (dx * dx + dz * dz <= 16.0) {                            // getDistanceSqFromDeltas(...) > 16.0
                return;
            }
        }
        this.mite$lastSurveyX = self.getX();
        this.mite$lastSurveyZ = self.getZ();
        if (self.level() instanceof final ServerLevel serverLevel) {
            MiteWorldMapHolder.survey(serverLevel, self.getBlockX(), self.getBlockZ(), 16, false);
        }
    }
}
