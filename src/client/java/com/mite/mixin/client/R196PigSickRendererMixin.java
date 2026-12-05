package com.mite.mixin.client;

import com.mite.client.MiteSickRenderState;
import com.mite.content.MiteLivestock;
import net.minecraft.client.renderer.entity.PigRenderer;
import net.minecraft.client.renderer.entity.state.PigRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.pig.Pig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 {@code bhi.java:28-30}：{@code isWell() ? body_texture : body_texture_sick}。 */
@Mixin(PigRenderer.class)
public class R196PigSickRendererMixin {
	private static final Identifier MITE_SICK_PIG = Identifier.fromNamespaceAndPath("mite", "textures/entity/pig/sick.png");

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mite$markSick(Pig entity, PigRenderState state, float partialTicks, CallbackInfo ci) {
		// R196 has one pig geometry; modern cold variants are incompatible with the legacy sick UV map.
		if (state.variant != null) {
			state.variant = new net.minecraft.world.entity.animal.pig.PigVariant(
					new net.minecraft.world.entity.variant.ModelAndTexture<>(
							net.minecraft.world.entity.animal.pig.PigVariant.ModelType.NORMAL,
							state.variant.modelAndTexture().asset()),
					state.variant.babyTexture(), state.variant.spawnConditions());
		}
		// Render states are reused across entities; bhi:28-30 selects anew for every pig.
		((MiteSickRenderState) state).mite$setSick(
				entity instanceof MiteLivestock livestock && !livestock.mite$isWell());
	}

	@Inject(method = "getTextureLocation", at = @At("HEAD"), cancellable = true)
	private void mite$sickTexture(PigRenderState state, CallbackInfoReturnable<Identifier> cir) {
		cir.setReturnValue(((MiteSickRenderState) state).mite$isSick() ? MITE_SICK_PIG
				: Identifier.fromNamespaceAndPath("mite", "textures/entity/pig/pig.png"));
	}
}