package com.mite.content;

import net.minecraft.world.phys.Vec3;

/** Owned bridge for the canonical player-bow arrow launch path. */
public interface MiteCanonicalArrowLaunch {
	void mite$r196CanonicalShootFromDirection(Vec3 direction, float speed, float wander);
}
