package com.mite.content;

import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/** Shared terminal operations for the A496/A497 empty-main-hand interaction ports. */
public final class R196LeashKnotReleaseSupport {
	private R196LeashKnotReleaseSupport() {
	}

	/** yg:53-72: living mobs, a feet-centred +/-7 box, and the actual holder identity. */
	public static List<Mob> leashedTo(Entity holder) {
		double x = holder.getX();
		double y = holder.getY();
		double z = holder.getZ();
		return holder.level().getEntitiesOfClass(Mob.class,
			new AABB(x - 7.0, y - 7.0, z - 7.0, x + 7.0, y + 7.0, z + 7.0),
			mob -> mob.isLeashed() && mob.getLeashHolder() == holder);
	}

	/**
	 * og:1204-1224. Keep the canonical last-mob test BEFORE clearing this holder.
	 * The public Leashable drop/remove methods cannot supply this exact operation:
	 * their notifyLeasheeRemoved uses a 32-wide all-Leashable query rather than yg's
	 * 14-wide Mob query. Use the same public terminal APIs as Leashable:122-136,
	 * with the knot notification replaced by the canonical test below.
	 */
	public static void release(Mob mob, boolean dropLead) {
		Entity holder = mob.getLeashHolder();
		if (!mob.isLeashed() || holder == null) {
			return;
		}
		if (holder instanceof LeashFenceKnotEntity && leashedTo(holder).size() == 1) {
			holder.discard();
		}
		mob.setLeashData(null);
		mob.onLeashRemoved();
		if (mob.level() instanceof ServerLevel level) {
			if (dropLead) {
				mob.spawnAtLocation(level, Items.LEAD);
			}
			level.getChunkSource().sendToTrackingPlayers(mob, new ClientboundSetEntityLinkPacket(mob, null));
		}
	}
}
