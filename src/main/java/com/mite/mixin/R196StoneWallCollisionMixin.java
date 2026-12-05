package com.mite.mixin;

import com.mite.content.MiteBlockSolidity;
import com.mite.content.MiteOoze;
import com.mite.content.MitePudding;
import com.mite.content.MiteR196DirectionalPumpkinBlock;
import com.mite.content.MiteR196LitDirectionalPumpkinBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 arn:23-76 and aqz:889-898: physical bounds depend on the mover, not on the model post. */
@Mixin(WallBlock.class)
abstract class R196StoneWallCollisionMixin {
	@Unique private static final VoxelShape MITE_MOB_WALL = Shapes.box(0, 0, 0, 1, 1.5, 1);
	@Unique private static final VoxelShape[] MITE_WALL_SHAPES = mite$wallShapes(false);
	@Unique private static final VoxelShape[] MITE_PUDDING_WALL_SHAPES = mite$wallShapes(true);

	@Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
	private void mite$useR196WallBounds(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context,
			CallbackInfoReturnable<VoxelShape> cir) {
		Block wall = state.getBlock();
		if (!mite$isR196Wall(wall) || !(context instanceof EntityCollisionContext query) || query.getEntity() == null) return;
		var entity = query.getEntity();
		if (entity instanceof Mob && !(entity instanceof Spider || entity instanceof MiteOoze
				|| entity instanceof MitePudding || entity instanceof Bat)) {
			cir.setReturnValue(MITE_MOB_WALL);
			return;
		}
		int mask = 0;
		if (mite$connects(level.getBlockState(pos.north()), wall)) mask |= 1;
		if (mite$connects(level.getBlockState(pos.south()), wall)) mask |= 2;
		if (mite$connects(level.getBlockState(pos.west()), wall)) mask |= 4;
		if (mite$connects(level.getBlockState(pos.east()), wall)) mask |= 8;
		cir.setReturnValue((entity instanceof MitePudding ? MITE_PUDDING_WALL_SHAPES : MITE_WALL_SHAPES)[mask]);
	}

	@Unique
	private static boolean mite$isR196Wall(Block block) {
		return block == Blocks.COBBLESTONE_WALL || block == Blocks.MOSSY_COBBLESTONE_WALL;
	}

	@Unique
	private static boolean mite$connects(BlockState state, Block wall) {
		Block block = state.getBlock();
		// Both modern ids are R196 block 139. arn:74-76 ignores wooden/nether fences,
		// but aog explicitly connects; aqz:446-450 excludes tile-entity blocks by default.
		if (mite$isR196Wall(wall) && mite$isR196Wall(block) || block instanceof FenceGateBlock) return true;
		if (block instanceof WallBlock || block instanceof EntityBlock || block instanceof MiteR196DirectionalPumpkinBlock
				|| block instanceof MiteR196LitDirectionalPumpkinBlock
				|| state.is(Blocks.PUMPKIN) || state.is(Blocks.CARVED_PUMPKIN) || state.is(Blocks.JACK_O_LANTERN)
				|| state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.SPONGE) || state.is(Blocks.WET_SPONGE)
				|| state.is(Blocks.TNT) || state.is(Blocks.GLOWSTONE) || state.is(Blocks.REDSTONE_LAMP)
				|| state.is(net.minecraft.tags.BlockTags.WOOL)) return false;
		BlockState base = block.defaultBlockState();
		return base.isSolidRender() && MiteBlockSolidity.isSolid(base);
	}

	@Unique
	private static VoxelShape[] mite$wallShapes(boolean pudding) {
		VoxelShape[] result = new VoxelShape[16];
		for (int mask = 0; mask < result.length; mask++) {
			double insetX = mask == 3 ? 5.0 / 16 : 0.25;
			double insetZ = mask == 12 ? 5.0 / 16 : 0.25;
			double height = pudding ? 1.5 : mask == 3 || mask == 12 ? 13.0 / 16 : 1.0;
			result[mask] = Shapes.box((mask & 4) == 0 ? insetX : 0, 0, (mask & 1) == 0 ? insetZ : 0,
					(mask & 8) == 0 ? 1 - insetX : 1, height, (mask & 2) == 0 ? 1 - insetZ : 1);
		}
		return result;
	}
}
