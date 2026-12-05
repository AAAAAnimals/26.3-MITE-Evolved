package com.mite.mixin;

import com.mite.content.MiteOoze;
import com.mite.content.MitePudding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 aog:27-49 and aqz:889-898, 960-970. */
@Mixin(FenceGateBlock.class)
abstract class R196FenceGateCollisionMixin {
	@Unique private static final VoxelShape MITE_GATE_MOB = Shapes.box(0, 0, 0, 1, 1.5, 1);
	@Unique private static final VoxelShape MITE_GATE_X = Shapes.box(0.375, 0.325F, 0, 0.625, 1, 1);
	@Unique private static final VoxelShape MITE_GATE_Z = Shapes.box(0, 0.325F, 0.375, 1, 1, 0.625);
	@Unique private static final VoxelShape MITE_GATE_PUDDING_X = Shapes.box(0.375, 0.325F, 0, 0.625, 1.5, 1);
	@Unique private static final VoxelShape MITE_GATE_PUDDING_Z = Shapes.box(0, 0.325F, 0.375, 1, 1.5, 0.625);

	@Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
	private void mite$useR196GateBounds(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context,
			CallbackInfoReturnable<VoxelShape> cir) {
		if (state.getValue(FenceGateBlock.OPEN)) {
			cir.setReturnValue(Shapes.empty());
			return;
		}
		var entity = context instanceof EntityCollisionContext query ? query.getEntity() : null;
		boolean x = state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.X;
		if (entity instanceof MitePudding) {
			cir.setReturnValue(x ? MITE_GATE_PUDDING_X : MITE_GATE_PUDDING_Z);
		} else if (entity instanceof Mob && !(entity instanceof Spider || entity instanceof MiteOoze || entity instanceof Bat)) {
			cir.setReturnValue(MITE_GATE_MOB);
		} else {
			cir.setReturnValue(x ? MITE_GATE_X : MITE_GATE_Z);
		}
	}
}
