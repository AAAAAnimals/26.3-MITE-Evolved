package com.mite.mixin;

import com.mite.content.MiteWoodSpider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 arh.addCollidingBoundsToList:23-27.
 * Wood spiders pass through leaves below blockY + 0.99F; item entities never collide.
 * Target the declaring class: LeavesBlock inherits getCollisionShape.
 */
@Mixin(BlockBehaviour.class)
public abstract class LeavesBlockCollisionMixin {
	@Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
	private void mite$woodSpiderLeaves(BlockState state, BlockGetter level, BlockPos pos,
			CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
		if (!(state.is(Blocks.OAK_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
				|| state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.JUNGLE_LEAVES))) return;
		if (context instanceof EntityCollisionContext entityContext) {
			Entity entity = entityContext.getEntity();
			// Preserve int + float before promotion to double (arh:25).
			if (entity instanceof ItemEntity
					|| entity instanceof MiteWoodSpider && pos.getY() + 0.99F > entity.getY()) {
				cir.setReturnValue(Shapes.empty());
			}
		}
	}
}
