package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteBoatLanding;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Predicate;

@Mixin(EntityGetter.class)
public interface R196BoatValidationCollisionMixin {
	@WrapOperation(method = "getEntityCollisions", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/EntityGetter;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
	private List<Entity> mite$validateHullContact(EntityGetter level, Entity source, AABB area,
			Predicate<Entity> predicate, Operation<List<Entity>> original) {
		return original.call(level, source, area, predicate).stream()
				.filter(entity -> MiteBoatLanding.keepCollision(source, entity)).toList();
	}
}
