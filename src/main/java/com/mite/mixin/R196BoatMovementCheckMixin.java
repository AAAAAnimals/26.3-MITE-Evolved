package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteBoatLanding;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** ka:214-246: retain the legacy hull contact margin without relaxing block collision validation. */
@Mixin(ServerGamePacketListenerImpl.class)
public class R196BoatMovementCheckMixin {
	@WrapOperation(method = "isEntityCollidingWithAnythingNew", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/LevelReader;getPreMoveCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/phys/Vec3;)Ljava/lang/Iterable;"))
	private Iterable<VoxelShape> mite$legacyHullContact(LevelReader level, Entity player, AABB area,
			Vec3 oldFeet, Operation<Iterable<VoxelShape>> original) {
		return MiteBoatLanding.withMovementCheck(player, area, () -> original.call(level, player, area, oldFeet));
	}
}
