package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A-323: arf.getCollisionBounds:19-29 adds one depth only for ss (item entities).
 * Entity movement reaches the three-argument state/block method through EntityCollisionContext.
 * The empty-context cache remains the ordinary (n-1)/8 collision shape.
 */
@Mixin(SnowLayerBlock.class)
public abstract class R196SnowLayerItemCollisionMixin {
	@Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
	private void mite$r196ItemSnowDepth(BlockState state, BlockGetter level, BlockPos pos,
			CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
		if (context instanceof EntityCollisionContext entityContext
				&& entityContext.getEntity() instanceof ItemEntity) {
			cir.setReturnValue(Shapes.box(0.0, 0.0, 0.0, 1.0,
					state.getValue(SnowLayerBlock.LAYERS) * 0.125, 1.0));
		}
	}
}
