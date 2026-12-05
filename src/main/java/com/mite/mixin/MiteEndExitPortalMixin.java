package com.mite.mixin;

import com.mite.content.MiteEndChunkGenerator;
import com.mite.content.MiteEndExitPortal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderDragon.class)
public abstract class MiteEndExitPortalMixin {
	/** sk.aB:451-452: after the upward move, yaw and body yaw both advance 20 degrees. */
	@Inject(method = "tickDeath", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V", shift = At.Shift.AFTER))
	private void mite$rotateDyingDragon(CallbackInfo ci) {
		EnderDragon dragon = (EnderDragon) (Object) this;
		dragon.setYRot(dragon.getYRot() + 20.0F);
		dragon.yBodyRot = dragon.getYRot();
	}

	/** sk.aB:462-463 generates the portal immediately before removing the dragon. */
	@Inject(method = "tickDeath", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V"))
	private void mite$createExit(CallbackInfo ci) {
		EnderDragon dragon = (EnderDragon) (Object) this;
		if (!(dragon.level() instanceof ServerLevel level)
				|| !(level.getChunkSource().getGenerator() instanceof MiteEndChunkGenerator)) return;
		MiteEndExitPortal.generate(new MiteEndExitPortal.World() {
			@Override public void set(int x, int y, int z, int id) {
				var block = switch (id) {
					case 0 -> Blocks.AIR;
					case 7 -> Blocks.BEDROCK;
					case 119 -> Blocks.END_PORTAL;
					case 122 -> Blocks.DRAGON_EGG;
					default -> throw new IllegalArgumentException("Unknown End exit block: " + id);
				};
				// aqw.a bypassed old placement validation; modern setBlock accepts
				// END_PORTAL directly and creates its block entity through ServerLevel.
				level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), 3);
			}
			@Override public void torch(int x, int y, int z, int dx, int dz) {
				Direction facing = dx < 0 ? Direction.WEST : dx > 0 ? Direction.EAST
						: dz < 0 ? Direction.NORTH : Direction.SOUTH;
				level.setBlock(new BlockPos(x, y, z), Blocks.WALL_TORCH.defaultBlockState()
						.setValue(WallTorchBlock.FACING, facing), 3);
			}
		}, Mth.floor(dragon.getX()), Mth.floor(dragon.getZ()));
	}
}
