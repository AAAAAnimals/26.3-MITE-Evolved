package com.mite.mixin;

import com.mite.content.MiteNavigatorFlags;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** alg:229-231: avoid-water is a hard exclusion. Host water descent clamps negative costs to zero. */
@Mixin(WalkNodeEvaluator.class)
public abstract class R196WaterPathNodeMixin extends NodeEvaluator {
	@Inject(method = "findAcceptedNode", at = @At("RETURN"), cancellable = true)
	private void mite$rejectWaterNode(int x, int y, int z, int jumps, double height, Direction direction,
			PathType previous, CallbackInfoReturnable<Node> cir) {
		Node node = cir.getReturnValue();
		if (node != null && MiteNavigatorFlags.of(this.mob).avoidsWater()
				&& (node.type == PathType.WATER || this.mob.level().getBlockState(new net.minecraft.core.BlockPos(node.x, node.y, node.z)).is(Blocks.WATER))) cir.setReturnValue(null);
	}
}
