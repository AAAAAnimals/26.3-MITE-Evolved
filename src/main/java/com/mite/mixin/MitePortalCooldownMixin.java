package com.mite.mixin;

import com.mite.content.MitePortalBlock;
import com.mite.content.MitePortalContract;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Portal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 nn.setInPortal:2117-2129 / nn.ac:2132-2134. */
@Mixin(Entity.class)
public abstract class MitePortalCooldownMixin {
	@Inject(method = "setAsInsidePortal", at = @At("HEAD"), cancellable = true)
	private void mite$resetPortalCooldown(Portal portal, BlockPos pos, CallbackInfo info) {
		Entity self = (Entity) (Object) this;
		if (portal instanceof MitePortalBlock && self.isOnPortalCooldown()) {
			self.setPortalCooldown(MitePortalContract.portalCooldown(self));
			info.cancel();
		}
	}
}
