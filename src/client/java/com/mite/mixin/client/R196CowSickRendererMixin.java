package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mite.client.MiteSickLivestockModels;
import com.mite.client.MiteSickRenderState;
import com.mite.content.MiteLivestock;
import net.minecraft.client.model.AdultAndBabyModelPair;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.animal.cow.CowModel;
import net.minecraft.client.renderer.entity.CowRenderer;
import net.minecraft.client.renderer.entity.state.CowRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.cow.Cow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** bgf:15-16. The separate mooshroom renderer retains bhf's normal appearance. */
@Mixin(CowRenderer.class)
public abstract class R196CowSickRendererMixin {
	@Unique private AdultAndBabyModelPair<CowModel> mite$sickModels;

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/animal/cow/Cow;Lnet/minecraft/client/renderer/entity/state/CowRenderState;F)V", at = @At("TAIL"))
	private void mite$markSick(Cow cow, CowRenderState state, float partialTicks, CallbackInfo ci) {
		((MiteSickRenderState) state).mite$setSick(cow instanceof MiteLivestock livestock && !livestock.mite$isWell());
	}

	@ModifyExpressionValue(method = "submit(Lnet/minecraft/client/renderer/entity/state/CowRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/AdultAndBabyModelPair;getModel(Z)Lnet/minecraft/client/model/Model;"))
	private Model<?> mite$sickModel(Model<?> original, CowRenderState state) {
		if (!((MiteSickRenderState) state).mite$isSick()) return original;
		if (this.mite$sickModels == null) this.mite$sickModels = MiteSickLivestockModels.cow();
		return this.mite$sickModels.getModel(state.isBaby);
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/CowRenderState;)Lnet/minecraft/resources/Identifier;", at = @At("HEAD"), cancellable = true)
	private void mite$sickTexture(CowRenderState state, CallbackInfoReturnable<Identifier> cir) {
		if (((MiteSickRenderState) state).mite$isSick())
			cir.setReturnValue(Identifier.withDefaultNamespace("textures/entity/cow/sick.png"));
	}
}
