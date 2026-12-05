package com.mite.mixin;

import com.mite.content.MiteUnderminable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.block.FallingBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** nn.D -> BlockFalling.b / BlockUnderminable.b: contact applies to projectiles too. */
@Mixin(Entity.class)
public abstract class R196FallingEntityContactMixin {
	@Inject(method = "checkInsideBlocks(Ljava/util/List;Lnet/minecraft/world/entity/InsideBlockEffectApplier$StepBasedCollector;)V", at = @At("HEAD"))
	private void mite$contactFallingBlocks(java.util.List<?> movement, InsideBlockEffectApplier.StepBasedCollector effects, CallbackInfo ci) {
		Entity self = (Entity)(Object)this;
		if (!(self.level() instanceof ServerLevel level) || self.isRemoved() || self.noPhysics) return;
		var box = self.getBoundingBox();
		for (int x=Mth.floor(box.minX+.001); x<=Mth.floor(box.maxX-.001); x++)
			for (int y=Mth.floor(box.minY+.001); y<=Mth.floor(box.maxY-.001); y++)
				for (int z=Mth.floor(box.minZ+.001); z<=Mth.floor(box.maxZ-.001); z++) {
					BlockPos pos = new BlockPos(x,y,z); var state = level.getBlockState(pos);
					if (MiteUnderminable.isUnderminable(state)) MiteUnderminable.undermine(level,pos);
					else if (state.getBlock() instanceof FallingBlock) MiteUnderminable.tryToFall(level,pos,state);
				}
	}
}
