package com.mite.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 vj:29-32, ary:125-128, mn:74-77: menu validity is not the reach used to open it. */
@Mixin(BaseContainerBlockEntity.class)
public abstract class R196ChestMenuValidityMixin {
	@Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
	private void mite$chestMenuValidity(Player player, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ChestBlockEntity chest) {
			Level level = chest.getLevel();
			var pos = chest.getBlockPos();
			cir.setReturnValue(level != null && player.level() == level && level.getBlockEntity(pos) == chest
					&& player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0);
		}
	}
}
