package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;

/** aqk.onBlockActivated: only floor-mounted skulls, yaw rounded to sixteenths. */
@Mixin(SkullBlock.class)
public abstract class R196SkullRotationMixin extends Block {
	protected R196SkullRotationMixin(BlockBehaviour.Properties properties) { super(properties); }
	@Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hit) {
		if (!level.isClientSide()) level.setBlock(pos, state.setValue(SkullBlock.ROTATION,
				Math.round(player.getYRot() / 22.5F) & 15), 2);
		return InteractionResult.SUCCESS;
	}
}
