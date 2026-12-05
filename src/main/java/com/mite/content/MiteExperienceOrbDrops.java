package com.mite.content;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;

/** Large XP awards use fewer persisted orbs while keeping each Value inside the signed-short NBT range. */
public final class MiteExperienceOrbDrops {
	public static final int LARGE_AWARD_THRESHOLD = 10_000;
	public static final int MAX_PERSISTED_ORB_VALUE = Short.MAX_VALUE;

	private MiteExperienceOrbDrops() {
	}

	/** Returns an empty list at or below the threshold; otherwise partitions the entire award without loss. */
	public static List<Integer> largeOrbValues(int totalExperience) {
		if (totalExperience <= LARGE_AWARD_THRESHOLD) {
			return List.of();
		}

		int capacity = 1 + (totalExperience - 1) / MAX_PERSISTED_ORB_VALUE;
		List<Integer> values = new ArrayList<>(capacity);
		int remaining = totalExperience;
		while (remaining > 0) {
			int value = Math.min(remaining, MAX_PERSISTED_ORB_VALUE);
			values.add(value);
			remaining -= value;
		}
		return List.copyOf(values);
	}

	/** Emits the requested large award and returns true; small awards stay on their existing canonical split path. */
	public static boolean awardLargeIfNeeded(ServerLevel level, Vec3 position, Vec3 roughDirection, int totalExperience) {
		List<Integer> values = largeOrbValues(totalExperience);
		if (values.isEmpty()) {
			return false;
		}

		for (int value : values) {
			level.addFreshEntity(new ExperienceOrb(level, position, roughDirection, value));
		}
		return true;
	}
}
