package com.mite.mixin;

import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** EntityCubic.updateSize uses 0.5*size; gelatinous/magma af() is always false. */
@Mixin(AbstractCubeMob.class)
public abstract class R196CubeGeometryMixin extends AgeableMob {
	protected R196CubeGeometryMixin(EntityType<? extends AgeableMob> type, Level level) { super(type, level); }
	@Inject(method = "getDefaultDimensions", at = @At("RETURN"), cancellable = true)
	private void mite$halfBlockCube(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
		if ((Object)this instanceof Slime || (Object)this instanceof MagmaCube) {
			float side = 0.5F * ((AbstractCubeMob)(Object)this).getSize();
			cir.setReturnValue(EntityDimensions.scalable(side, side));
		}
	}
	@Override public boolean isOnFire() {
		return (Object)this instanceof Slime || (Object)this instanceof MagmaCube ? false : super.isOnFire();
	}
}
