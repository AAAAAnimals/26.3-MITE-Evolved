package com.mite.content;

import net.minecraft.world.entity.Entity;

/** Transient bridge between the two W01 ordinary-Enderman mixins; no NBT or target-selector state. */
public interface W01EndermanAccess {
	boolean mite$enderRandomTeleport();
	boolean mite$enderTeleportTowards(Entity target);
	boolean mite$enderTeleportToValuable();
	boolean mite$enderTeleport(double x, double y, double z);
}
