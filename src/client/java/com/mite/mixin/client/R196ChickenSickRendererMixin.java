package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.client.MiteSickLivestockModels;
import com.mite.client.MiteSickRenderState;
import com.mite.content.MiteLivestock;
import net.minecraft.client.model.AdultAndBabyModelPair;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.animal.chicken.ChickenModel;
import net.minecraft.client.renderer.entity.ChickenRenderer;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.chicken.Chicken;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** bge:19-20; do not use the modern chick or cold-chicken UVs with the old skin. */
@Mixin(ChickenRenderer.class)
public abstract class R196ChickenSickRendererMixin {
	@Unique private AdultAndBabyModelPair<ChickenModel> mite$sickModels;

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/animal/chicken/Chicken;Lnet/minecraft/client/renderer/entity/state/ChickenRenderState;F)V", at = @At("TAIL"))
	private void mite$markSick(Chicken chicken, ChickenRenderState state, float partialTicks, CallbackInfo ci) {
		((MiteSickRenderState) state).mite$setSick(chicken instanceof MiteLivestock livestock && !livestock.mite$isWell());
	}

	@ModifyExpressionValue(method = "submit(Lnet/minecraft/client/renderer/entity/state/ChickenRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/AdultAndBabyModelPair;getModel(Z)Lnet/minecraft/client/model/Model;"))
	private Model<?> mite$sickModel(Model<?> original, ChickenRenderState state) {
		if (!((MiteSickRenderState) state).mite$isSick()) return original;
		if (this.mite$sickModels == null) this.mite$sickModels = MiteSickLivestockModels.chicken();
		return this.mite$sickModels.getModel(state.isBaby);
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/ChickenRenderState;)Lnet/minecraft/resources/Identifier;", at = @At("HEAD"), cancellable = true)
	private void mite$sickTexture(ChickenRenderState state, CallbackInfoReturnable<Identifier> cir) {
		if (((MiteSickRenderState) state).mite$isSick())
			cir.setReturnValue(Identifier.withDefaultNamespace("textures/entity/chicken/sick.png"));
	}
}
