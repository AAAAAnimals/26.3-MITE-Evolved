package com.mite.mixin;

import com.mite.content.MiteOoze;
import com.mite.content.MitePudding;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** aoh:11-58 + aqz.useFullBlockForCollisions:884-898: players use the actual one-block rails. */
@Mixin(CrossCollisionBlock.class)
public abstract class R196FenceCollisionMixin {
	@Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
	private void mite$fenceBounds(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context,
			CallbackInfoReturnable<VoxelShape> cir) {
		if (!((Object)this instanceof FenceBlock)) return;
		var entity = context instanceof EntityCollisionContext query ? query.getEntity() : null;
		if (entity instanceof Mob && !(entity instanceof Spider || entity instanceof MiteOoze || entity instanceof Bat || entity instanceof MitePudding)) {
			cir.setReturnValue(Shapes.box(0,0,0,1,1.5,1)); return;
		}
		boolean north = state.getValue(BlockStateProperties.NORTH), south = state.getValue(BlockStateProperties.SOUTH);
		boolean west = state.getValue(BlockStateProperties.WEST), east = state.getValue(BlockStateProperties.EAST);
		double top = entity instanceof MitePudding ? 1.5 : 1.0;
		VoxelShape shape = Shapes.empty();
		if (north || south) shape = Shapes.or(shape, Shapes.box(.375,0,north?0:.375,.625,top,south?1:.625));
		if (west || east) shape = Shapes.or(shape, Shapes.box(west?0:.375,0,.375,east?1:.625,top,.625));
		if (!(north || south || west || east)) shape = Shapes.box(.375,0,.375,.625,top,.625);
		cir.setReturnValue(shape);
	}
}
