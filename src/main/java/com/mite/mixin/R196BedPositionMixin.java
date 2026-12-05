package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

/**
 * R196 床位固定位置（{@code uf.java:1379-1415 setPositionAndRotationInBed}）：
 *
 * <pre>
 * bed_direction 0: offset (0.5, 0.9)   1: (0.1, 0.5)   2: (0.5, 0.1)   default(3): (0.9, 0.5)
 * x = bed.x + offset_x;  y = bed.y + 0.7626F;  z = bed.z + offset_z;
 * yaw = bed_direction * 90.0F - 180.0F;
 * </pre>
 *
 * <p>Both initial entry and synchronized repositioning call the double/BlockPos overload.
 * Hook that shared validated path so first entry also receives the canonical pose.
 *
 * <p>R196 {@code bed_direction} = 床 metadata &amp; 3 = 床头朝向；现代等价 = {@link BedBlock#FACING}（床头方向）：
 * SOUTH→0、WEST→1、NORTH→2、EAST→3（{@code anb.a} 的床尾到床头方向）。
 */
@Mixin(LivingEntity.class)
public abstract class R196BedPositionMixin {
	@Inject(method = "setPosToBed(DLnet/minecraft/core/BlockPos;)V", at = @At("RETURN"))
	private void mite$r196BedPosition(double sleepHeight, BlockPos bedPosition,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {

		LivingEntity self = (LivingEntity) (Object) this;
		BlockState state = self.level().getBlockState(bedPosition);
		Direction facing = state.hasProperty(BedBlock.FACING) ? state.getValue(BedBlock.FACING) : Direction.NORTH;
		float offsetX;
		float offsetZ;
		float yaw;

		switch (facing) {
			case SOUTH -> {
				offsetX = 0.5F;
				offsetZ = 0.9F;
				yaw = -180.0F;
			}
			case WEST -> {
				offsetX = 0.1F;
				offsetZ = 0.5F;
				yaw = -90.0F;
			}
			case NORTH -> {
				offsetX = 0.5F;
				offsetZ = 0.1F;
				yaw = 0.0F;
			}
			default -> {
				offsetX = 0.9F;
				offsetZ = 0.5F;
				yaw = 90.0F;
			}
		}

		// anb.a:0-3 is the foot-to-head vector S/W/N/E, opposite getDirectionFacing.
		// uf:1400-1403 stores a float eye coordinate; nn.setPosition subtracts N=0.2F.
		float x = bedPosition.getX() + offsetX;
		float eyeY = bedPosition.getY() + 0.7626F;
		float z = bedPosition.getZ() + offsetZ;
		self.setPos(x, (double) eyeY - 0.2F, z);
		self.setYRot(yaw);
		self.setYHeadRot(yaw);
		self.setXRot(0.0F);
		self.xOld = self.xo = self.getX();
		self.yOld = self.yo = self.getY();
		self.zOld = self.zo = self.getZ();
		self.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
	}
}
