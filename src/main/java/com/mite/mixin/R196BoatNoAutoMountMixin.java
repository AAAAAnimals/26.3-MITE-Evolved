package com.mite.mixin;

import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A-368：R196 sq.java:360-369 邻近实体循环只对其它船调用 f 推挤，从不 mount；
 * 关闭现代 AbstractBoat.tick 的 addNewPassengers 自动收容。
 */
@Mixin(AbstractBoat.class)
public abstract class R196BoatNoAutoMountMixin {
	@ModifyVariable(method = "tick", at = @At(value = "STORE"), ordinal = 0)
	private boolean mite$r196NoAutoMount(boolean addNewPassengers) {
		return false;
	}
}
