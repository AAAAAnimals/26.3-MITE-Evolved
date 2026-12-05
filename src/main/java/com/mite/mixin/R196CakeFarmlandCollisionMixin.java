package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A-325/A-327: anh.getCollisionBounds:38-44 and aof.getCollisionBounds:25-27.
 * CakeBlock and FarmlandBlock inherit this collision method from BlockBehaviour.
 * MiteRaycast explicitly retains their distinct state/ray tops (1/2 and 15/16).
 * This adapts local bounds; canonical cake's world-coordinate int+float rounding is not recreated.
 */
@Mixin(BlockBehaviour.class)
public abstract class R196CakeFarmlandCollisionMixin {
	@Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
	private void mite$r196CakeAndFarmlandPhysics(BlockState state, BlockGetter level, BlockPos pos,
			CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
		if (state.is(Blocks.FARMLAND)) {
			cir.setReturnValue(Shapes.block());
		} else if (state.is(Blocks.CAKE)) {
			int bites = state.getValue(CakeBlock.BITES);
			// anh:17-18/73-74 permits metadata 0..5; do not invent semantics for modern bites=6.
			if (bites < 6) {
				cir.setReturnValue(Shapes.box((1 + bites * 2) / 16.0F, 0.0, 0.0625F,
						0.9375F, 0.4375F, 0.9375F));
			}
		}
	}
}
