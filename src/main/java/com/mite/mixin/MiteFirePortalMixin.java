package com.mite.mixin;

import com.mite.content.MitePortalBuilder;
import com.mite.content.MitePortalGate;
import com.mite.content.W02SparkBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 aoi.a (aoi.java:272-280) -> aps.o_ (aps.java:95-149).
 *
 * 26.3 moved the fire placement callback to FireBlock.onPlace.  This is a
 * call-chain migration, not the modern PortalShape algorithm: when the newly
 * placed fire is above obsidian, run the R196 six-cell activation first and
 * cancel vanilla's onPlace so the legacy destination state is retained.
 */
@Mixin(FireBlock.class)
public abstract class MiteFirePortalMixin {
	@Inject(method = "onPlace", at = @At("HEAD"), cancellable = true)
	private void mite$activatePortal(BlockState state, Level level, BlockPos pos,
			BlockState oldState, boolean movedByPiston, CallbackInfo info) {
		if (level.isClientSide() || !level.getBlockState(pos.below()).is(Blocks.OBSIDIAN)) return;

		boolean activated = MitePortalBuilder.activate(new MitePortalBuilder.ActivationWorld() {
			@Override public boolean end() { return level.dimension() == Level.END; }
			@Override public int block(int x, int y, int z) {
				BlockState candidate = level.getBlockState(new BlockPos(x, y, z));
				if (candidate.isAir()) return 0;
				if (candidate.is(Blocks.OBSIDIAN)) return 49;
				if (candidate.is(Blocks.FIRE)) return 51;
				if (W02SparkBlock.instance() != null && candidate.is(W02SparkBlock.instance())) return -2;
				return -1;
			}
			@Override public boolean spark(int blockId) { return blockId == -2; }
			@Override public boolean touchingBottomBedrock(int x, int y, int z) {
				return MitePortalGate.touchingBottomBedrock(level, x, y, z);
			}
			@Override public void setPortal(int x, int y, int z, int metadata, int flags, boolean alongX) {
				level.setBlock(new BlockPos(x, y, z), com.mite.content.MitePortalBlock.stateForFrame(metadata, alongX), flags);
			}
			@Override public int portalType(int x, int y, int z, boolean testRunegate) {
				return MitePortalGate.portalType(level, x, y, z, testRunegate);
			}
		}, pos.getX(), pos.getY(), pos.getZ());
		if (activated) info.cancel();
	}
}
