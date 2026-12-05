package com.mite.content;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.AABB;

/** Client collision adapter: exact synchronized hull; R196 eight-tick display interpolation stays on the entity. */
public final class MiteBoatCollisionBounds {
	private MiteBoatCollisionBounds() { }
	// Maximum R196 hull speed (0.25) times remote interpolation length (3 + 5).
	public static final double SEARCH_MARGIN = 0.25 * 8;

	public static AABB box(Entity entity) {
		AABB visible = entity.getBoundingBox();
		if (!(entity instanceof AbstractBoat boat) || boat.isLocalInstanceAuthoritative()) return visible;
		var target = boat.getInterpolation().target();
		return target == null ? visible : visible.move(target.position().subtract(boat.position()));
	}
}
