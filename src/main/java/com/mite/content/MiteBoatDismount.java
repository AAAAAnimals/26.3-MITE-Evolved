package com.mite.content;

import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** uf.a(null):537-550 -> of.l:1536-1563; jv.N=0 makes the server's origin the feet. */
public final class MiteBoatDismount {
	private MiteBoatDismount() { }

	public static Vec3 findExit(AbstractBoat boat, LivingEntity passenger) {
		Vec3 fallback = new Vec3(boat.getX(), boat.getBoundingBox().maxY, boat.getZ());
		var level = passenger.level();
		return search(passenger.position(), passenger.getDimensions(Pose.STANDING).makeBoundingBox(passenger.position()),
				fallback, box -> !level.getBlockCollisions(passenger, box).iterator().hasNext(),
				pos -> MiteR196BlockFaces.isTopFlatAndSolid(level.getBlockState(pos)),
				pos -> level.getBlockState(pos).is(Blocks.WATER));
	}

	/** Keep the original truncation, X/Z iteration order, first high-solid and last low/water candidate. */
	public static Vec3 search(Vec3 feet, AABB body, Vec3 fallback, Predicate<AABB> clear,
			Predicate<BlockPos> solidTop, Predicate<BlockPos> water) {
		Vec3 exit = fallback;
		for (double dx = -1.5; dx < 2.0; dx++) {
			for (double dz = -1.5; dz < 2.0; dz++) {
				if (dx == 0.0 && dz == 0.0) continue;
				int x = (int) (feet.x + dx), z = (int) (feet.z + dz), y = (int) feet.y;
				if (!clear.test(body.move(dx, 1.0, dz))) continue;
				Vec3 candidate = feet.add(dx, 1.0, dz);
				if (solidTop.test(new BlockPos(x, y, z))) return candidate;
				BlockPos below = new BlockPos(x, y - 1, z);
				if (solidTop.test(below) || water.test(below)) exit = candidate;
			}
		}
		return exit;
	}
}
