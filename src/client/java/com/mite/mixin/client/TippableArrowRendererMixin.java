package com.mite.mixin.client;

import com.mite.client.MiteArrowTexture;
import com.mite.content.MiteArrows;

import net.minecraft.client.renderer.entity.TippableArrowRenderer;
import net.minecraft.client.renderer.entity.state.TippableArrowRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.projectile.arrow.Arrow;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 箭实体按**材质**显示贴图（原包 {@code textures/entity/arrows/<material>.png}，32×32，与现代
 * {@code ModelLayers.ARROW} 同尺寸）。现代 {@code TippableArrowRenderer} 只用普通/药箭两种贴图；
 * 此处从箭的 pickup 物品取 R196 材质名，择对应贴图。
 */
@Mixin(TippableArrowRenderer.class)
public class TippableArrowRendererMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mite$captureArrowMaterial(Arrow entity, TippableArrowRenderState state, float partialTicks,
			CallbackInfo ci) {
		if (state instanceof MiteArrowTexture texture) {
			texture.mite$setArrowMaterial(MiteArrows.materialName(entity.getPickupItemStackOrigin()));
		}
	}

	@Inject(method = "getTextureLocation", at = @At("HEAD"), cancellable = true)
	private void mite$arrowTexture(TippableArrowRenderState state, CallbackInfoReturnable<Identifier> cir) {
		if (state instanceof MiteArrowTexture texture) {
			String material = texture.mite$arrowMaterial();

			if (material != null) {
				cir.setReturnValue(Identifier.fromNamespaceAndPath("mite",
						"textures/entity/arrows/" + material + ".png"));
			}
		}
	}
}
