package com.mite.mixin;

import com.mite.content.MiteWebContactState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** nn.K, nn.moveEntity:928-936, D:1243-1269 and am:2324-2327, restricted to web effects. */
@Mixin(Entity.class)
public abstract class W07R196WebContactMixin implements MiteWebContactState {
	@Unique private boolean mite$inWeb;

	@Override public boolean mite$isInWeb() { return this.mite$inWeb; }

	// The invocation lies inside !noPhysics, after the host's piston early return.
	@ModifyVariable(method = "move", argsOnly = true, ordinal = 0,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/util/profiling/Profiler;get()Lnet/minecraft/util/profiling/ProfilerFiller;"))
	private Vec3 mite$consumeWeb(Vec3 movement) {
		Entity self = (Entity) (Object) this;
		if (this.mite$inWeb && !(self instanceof FallingBlockEntity)) {
			this.mite$inWeb = false;
			self.setDeltaMovement(Vec3.ZERO);
			return movement.multiply(0.25, (double) 0.05F, 0.25);
		}
		return movement;
	}

	// Host scans the complete movement trail later. Do not let that second web model
	// overwrite canonical K or add another independent speed multiplier.
	@Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
	private void mite$ignoreHostWeb(BlockState state, Vec3 multiplier, CallbackInfo ci) {
		if (state.is(Blocks.COBWEB)) ci.cancel();
	}

	// nn.D follows movement emission/step callbacks. This host invocation is unique,
	// lies in the normal non-removed movement branch, and avoids all other returns.
	@Inject(method = "move", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBlockSpeedFactor()F"))
	private void mite$webAtMovementDestination(MoverType type, Vec3 movement, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		// EntityArachnid.am, sm.am and uf.am(flying) are exact canonical exceptions.
		if (self instanceof Spider || self instanceof WitherBoss
				|| self instanceof Player player && player.getAbilities().flying) return;
		AABB box = self.getBoundingBox();
		int x0 = Mth.floor(box.minX + 0.001), y0 = Mth.floor(box.minY + 0.001), z0 = Mth.floor(box.minZ + 0.001);
		int x1 = Mth.floor(box.maxX - 0.001), y1 = Mth.floor(box.maxY - 0.001), z1 = Mth.floor(box.maxZ - 0.001);
		if (y0 > 255 || y1 < 0) return;
		for (int x = x0; x <= x1; x++) {
			for (int y = y0; y <= y1; y++) {
				for (int z = z0; z <= z1; z++) {
					if (self.level().getBlockState(new BlockPos(x, y, z)).is(Blocks.COBWEB)) {
						this.mite$inWeb = true;
						self.resetFallDistance();
					}
				}
			}
		}
	}
}
