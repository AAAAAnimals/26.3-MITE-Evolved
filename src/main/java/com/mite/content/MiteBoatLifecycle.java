package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class MiteBoatLifecycle {
	private MiteBoatLifecycle() { }
	/** nn.getBlockRestingOn3: existence only; the allowance argument is ignored by R196. */
	public static boolean hasRestingBlock(AbstractBoat boat) {
		if (!boat.onGround() || boat.isPassenger()) return false;
		var box = boat.getBoundingBox();
		var context = net.minecraft.world.phys.shapes.CollisionContext.of(boat);
		for (int x = net.minecraft.util.Mth.floor(box.minX); x <= net.minecraft.util.Mth.ceil(box.maxX) - 1; x++) {
			for (int z = net.minecraft.util.Mth.floor(box.minZ); z <= net.minecraft.util.Mth.ceil(box.maxZ) - 1; z++) {
				for (int y = net.minecraft.util.Mth.floor(box.minY) - 1; y <= net.minecraft.util.Mth.ceil(box.maxY) - 1; y++) {
					var pos = new net.minecraft.core.BlockPos(x, y, z);
					var shape = boat.level().getBlockState(pos).getCollisionShape(boat.level(), pos, context);
					if (!shape.isEmpty() && shape.bounds().maxY + y == box.minY) return true;
				}
			}
		}
		return false;
	}
	/** sq:329-336/484-491: the same five separate drops for a wreck or a sixth squid hit. */
	public static void dropBrokenHull(AbstractBoat boat) {
		if (!(boat.level() instanceof ServerLevel server)) return;
		for (int i = 0; i < 3; i++) boat.spawnAtLocation(server, new ItemStack(Items.OAK_PLANKS), 0.3F);
		for (int i = 0; i < 2; i++) boat.spawnAtLocation(server, new ItemStack(Items.STICK), 0.3F);
	}
}
