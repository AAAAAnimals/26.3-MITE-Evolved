package com.mite.content;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/** R196 ka:214-246 accepts shallow hull overlap; nn:991-1000 rests exactly on the hull. */
public final class MiteBoatLanding {
	private MiteBoatLanding() { }
	public static final double CONTACT_MARGIN = 0.0625;
	private record Check(Entity player, AABB innerBox) { }
	private static final ThreadLocal<Check> MOVEMENT_CHECK = new ThreadLocal<>();

	/** Scope only the eager entity query in the host's movement validation. Block queries stay native. */
	public static <T> T withMovementCheck(Entity player, AABB hostInnerBox, Supplier<T> query) {
		Check previous = MOVEMENT_CHECK.get();
		MOVEMENT_CHECK.set(new Check(player, hostInnerBox.deflate(CONTACT_MARGIN - (double)1.0E-5F)));
		try { return query.get(); }
		finally {
			if (previous == null) MOVEMENT_CHECK.remove(); else MOVEMENT_CHECK.set(previous);
		}
	}

	public static boolean keepCollision(Entity source, Entity candidate) {
		Check check = MOVEMENT_CHECK.get();
		return check == null || check.player != source || !(candidate instanceof AbstractBoat)
				|| candidate.getBoundingBox().intersects(check.innerBox);
	}

	/**
	 * A new synchronized hull target can rise through feet that landed on the previous target.
	 * Shapes cannot clip downward movement from an already overlapping box. Recover only that
	 * grounded, descending, shallow top contact, then run the normal collision solver from the top.
	 * No jump impulse, hull prediction, display interpolation or server position is changed.
	 */
	public static Vec3 support(Entity player, Vec3 requested, Vec3 collided) {
		if (!player.onGround() || requested.y >= 0.0 || collided.y > 0.0
				|| player.noPhysics || player.isPassenger()) return collided;
		Level level = player.level();
		AABB body = player.getBoundingBox();
		double lift = 0.0;
		for (Entity entity : level.getEntities(player, body.inflate(MiteBoatCollisionBounds.SEARCH_MARGIN),
				e -> e instanceof AbstractBoat && !e.isRemoved() && player.canCollideWith(e))) {
			AABB hull = MiteBoatCollisionBounds.box(entity);
			double overlap = hull.maxY - body.minY;
			if (overlap <= 0.0 || overlap > CONTACT_MARGIN || !overlapsHorizontally(body, hull)
					|| !overlapsHorizontally(body.move(requested.x, 0.0, requested.z), hull)) continue;
			lift = Math.max(lift, overlap);
		}
		if (lift == 0.0) return collided;
		AABB raised = body.move(0.0, lift, 0.0);
		if (!level.noCollision(player, raised.deflate(1.0E-7))) return collided;
		var colliders = level.getEntityCollisions(player, raised.expandTowards(requested));
		Vec3 supported = Entity.collideBoundingBox(player, requested, raised, level, colliders);
		return supported.add(0.0, lift, 0.0);
	}

	private static boolean overlapsHorizontally(AABB a, AABB b) {
		return a.minX < b.maxX && a.maxX > b.minX && a.minZ < b.maxZ && a.maxZ > b.minZ;
	}
}
