package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mite.content.MiteBoatCollisionBounds;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Predicate;

/** Keep the local player's support/side collisions on the latest hull, rather than the delayed visual hull. */
@Mixin(EntityGetter.class)
public interface R196BoatCollisionSyncMixin {
	@WrapOperation(method = "getEntityCollisions", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/EntityGetter;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
	private List<Entity> mite$includeSynchronizedHullCandidates(EntityGetter level, Entity source, AABB area,
			Predicate<Entity> predicate, Operation<List<Entity>> original) {
		if (!(source instanceof LocalPlayer)) return original.call(level, source, area, predicate);
		return original.call(level, source, area.inflate(MiteBoatCollisionBounds.SEARCH_MARGIN), predicate).stream()
				.filter(entity -> MiteBoatCollisionBounds.box(entity).intersects(area)).toList();
	}

	@WrapOperation(method = "getEntityCollisions", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
	private AABB mite$useSynchronizedHullForCollision(Entity entity, Operation<AABB> original,
			@Local(argsOnly = true) Entity source) {
		return source instanceof LocalPlayer ? MiteBoatCollisionBounds.box(entity) : original.call(entity);
	}
}
