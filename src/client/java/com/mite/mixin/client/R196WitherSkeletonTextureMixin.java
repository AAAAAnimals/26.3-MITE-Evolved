package com.mite.mixin.client;

import com.mite.client.MiteWitherSkeletonState;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 bhm.a(tr):32-41：普通 tr 的 bV()==1 → textures[1] = wither_skeleton（R196 原包贴图）。 */
@Mixin(SkeletonRenderer.class)
public abstract class R196WitherSkeletonTextureMixin {
	@Unique private static final Identifier MITE$WITHER =
			Identifier.fromNamespaceAndPath("mite", "textures/entity/skeleton/wither_skeleton.png");

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/SkeletonRenderState;)Lnet/minecraft/resources/Identifier;",
			at = @At("HEAD"), cancellable = true)
	private void mite$witherTexture(SkeletonRenderState state, CallbackInfoReturnable<Identifier> cir) {
		if ((Object) this.getClass() == SkeletonRenderer.class && state instanceof MiteWitherSkeletonState holder
				&& holder.mite$isWitherType()) {
			cir.setReturnValue(MITE$WITHER);
		}
	}
}