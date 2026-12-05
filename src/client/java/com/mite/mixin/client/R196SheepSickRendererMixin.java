package com.mite.mixin.client;

import com.mite.client.MiteSickRenderState;
import com.mite.content.MiteLivestock;
import net.minecraft.client.renderer.entity.SheepRenderer;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.sheep.Sheep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 {@code bhk.java:31-40}：病羊体表换 {@code textures/entity/sheep/sick}（羊毛层不变）。 */
@Mixin(SheepRenderer.class)
public class R196SheepSickRendererMixin {
	private static final Identifier MITE_SICK_SHEEP = Identifier.fromNamespaceAndPath("mite", "textures/entity/sheep/sick.png");

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mite$markSick(Sheep entity, SheepRenderState state, float partialTicks, CallbackInfo ci) {
		((MiteSickRenderState) state).mite$setSick(
				entity instanceof MiteLivestock livestock && !livestock.mite$isWell());
	}

	@Inject(method = "getTextureLocation", at = @At("HEAD"), cancellable = true)
	private void mite$sickTexture(SheepRenderState state, CallbackInfoReturnable<Identifier> cir) {
		if (((MiteSickRenderState) state).mite$isSick()) {
			cir.setReturnValue(MITE_SICK_SHEEP);
		}
	}
}