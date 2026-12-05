package com.mite.mixin.client;

import com.mite.client.MiteMoonTintState;
import com.mite.content.MiteMoon;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.dimension.DimensionType.Skybox;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 bfl:848-872: choose phase and RGB from the same overworld clock sample. */
@Mixin(SkyRenderer.class)
public abstract class R196MoonDiscMixin {
	@Unique private static final MoonPhase[] mite$PHASES = MoonPhase.values();
	@Unique private int mite$moonTint;

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mite$captureMoon(ClientLevel level, float partialTicks, Camera camera, SkyRenderState state, CallbackInfo ci) {
		MiteMoonTintState tint = (MiteMoonTintState) state;
		tint.mite$moonTint(0);
		if (!Level.OVERWORLD.equals(level.dimension()) || state.skybox == Skybox.NONE || state.skybox == Skybox.END) return;
		long time = level.getOverworldClockTime();
		state.moonPhase = mite$PHASES[Math.floorMod(MiteMoon.phase(time), mite$PHASES.length)];
		tint.mite$moonTint(MiteMoon.isBloodMoon(time) ? 1 : MiteMoon.isHarvestMoon(time) ? 2 : MiteMoon.isBlueMoon(time) ? 3 : 0);
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void mite$useExtractedTint(GpuBufferSlice fog, SkyRenderState state, CallbackInfo ci) {
		this.mite$moonTint = ((MiteMoonTintState) state).mite$moonTint();
	}

	@ModifyArg(method = "renderMoon", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/DynamicGpuData;writeTransform(Lorg/joml/Matrix4f;Lorg/joml/Vector4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"), index = 1)
	private Vector4f mite$tintMoon(Vector4f color) {
		return switch (this.mite$moonTint) {
			case 1 -> color.set(0.6F, 0.2F, 0.1F, color.w);
			case 2 -> color.set(1.0F, 0.8F, 0.45F, color.w);
			case 3 -> color.set(0.66F, 0.74F, 1.0F, color.w);
			default -> color;
		};
	}

	@Mixin(SkyRenderState.class)
	public abstract static class State implements MiteMoonTintState {
		@Unique private int mite$moonTint;

		@Override public int mite$moonTint() { return this.mite$moonTint; }
		@Override public void mite$moonTint(int tint) { this.mite$moonTint = tint; }
	}
}
