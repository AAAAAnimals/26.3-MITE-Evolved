package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-395：R196 are extends BlockFalling（are.java:1-20）；BlockFalling.java:11-14,23-25,34-67：
 * onPlace 排本方块 2tick，到期下方 AIR 且 y>=0 → 生成携带本方块的下落实体。不接邻居变化（are 覆盖）。
 */
@Mixin(TntBlock.class)
public abstract class R196TntBlockGravityMixin extends Block {
	public R196TntBlockGravityMixin(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Inject(method = "onPlace", at = @At("HEAD"))
	private void mite$r196ScheduleFall(BlockState state, Level level, BlockPos pos, BlockState oldState,
			boolean movedByPiston, CallbackInfo ci) {
		if (!level.isClientSide()) level.scheduleTick(pos, this, 2);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		BlockPos below = pos.below();
		if (com.mite.content.MiteFallingPhysics.canFallDownTo(level, below, state) && pos.getY() >= level.getMinY()) { // J13-02: BlockFalling.canFallDownTo:77-80
			FallingBlockEntity.fall(level, pos, state);
		}
	}
}
