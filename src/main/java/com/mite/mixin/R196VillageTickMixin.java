package com.mite.mixin;

import java.util.function.BooleanSupplier;

import com.mite.content.MiteVillageData;

import net.minecraft.server.level.ServerLevel;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村庄集合的世界驱动（{@code abw} 每 tick 调 {@code rm.a()}）。
 *
 * <p>现代由 {@code ServerLevel.tick} 驱动：世界（含各维度）每 tick 调用一次
 * {@link MiteVillageData#tick(ServerLevel)}（R196 的 {@code all} 世界保存数据按世界各存一份，语义一致）。
 */
@Mixin(ServerLevel.class)
public class R196VillageTickMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$villageTick(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
		ServerLevel self = (ServerLevel) (Object) this;
		MiteVillageData.get(self).tick(self);
	}
}
