package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.client.R196Glint;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** bhb:118–149: worn armor uses the rendered entity's interpolated age. */
@Mixin(ModelFeatureRenderer.class)
abstract class R196ArmorGlintAgeMixin {
	@WrapOperation(method = "prepareModel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer;getVertexBuilder(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
	private VertexConsumer mite$prepareArmorAge(ModelFeatureRenderer renderer, RenderType type, Operation<VertexConsumer> original,
			ModelFeatureRenderer.Submit<?> submit) {
		if (!R196Glint.isArmor(type) || !(submit.state() instanceof EntityRenderState state)) return original.call(renderer, type);
		Float previous = R196Glint.setArmorAge(state.ageInTicks);
		try {
			return original.call(renderer, type);
		} finally {
			R196Glint.restoreArmorAge(previous);
		}
	}
}
