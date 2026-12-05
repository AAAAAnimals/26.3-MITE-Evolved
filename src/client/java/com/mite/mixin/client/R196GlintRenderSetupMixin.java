package com.mite.mixin.client;

import com.mite.client.R196Glint;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Bind the unmodified R196 sprite wherever the host requests its own foil texture. */
@Mixin(RenderSetup.RenderSetupBuilder.class)
abstract class R196GlintRenderSetupMixin {
	@Unique private static final Identifier MITE_GLINT = Identifier.fromNamespaceAndPath("mite", "textures/misc/r196_enchanted_item_glint.png");
	@Unique private static final TextureTransform MITE_ITEM = new TextureTransform("mite_r196_item_glint", R196Glint::item);
	@Unique private static final TextureTransform MITE_ARMOR = new TextureTransform("mite_r196_armor_glint", R196Glint::armor);

	@ModifyVariable(method = {"withTexture(Ljava/lang/String;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderSetup$RenderSetupBuilder;", "withTexture(Ljava/lang/String;Lnet/minecraft/resources/Identifier;Ljava/util/function/Supplier;)Lnet/minecraft/client/renderer/rendertype/RenderSetup$RenderSetupBuilder;"}, at = @At("HEAD"), argsOnly = true)
	private Identifier mite$originalGlintTexture(Identifier texture) {
		return texture.equals(ItemFeatureRenderer.ENCHANTED_GLINT_ITEM) || texture.equals(ItemFeatureRenderer.ENCHANTED_GLINT_ARMOR) ? MITE_GLINT : texture;
	}

	@ModifyVariable(method = "setTextureTransform", at = @At("HEAD"), argsOnly = true)
	private TextureTransform mite$legacyGlintPhases(TextureTransform transform) {
		if (transform == TextureTransform.ARMOR_ENTITY_GLINT_TEXTURING) return MITE_ARMOR;
		if (transform == TextureTransform.GLINT_TEXTURING || transform == TextureTransform.ENTITY_GLINT_TEXTURING) return MITE_ITEM;
		return transform;
	}
}
