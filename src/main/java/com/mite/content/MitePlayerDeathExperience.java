package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;

/** Marks only player-death XP awards so newly constructed orbs receive the canonical negative initial age. */
public final class MitePlayerDeathExperience {
	private static final ThreadLocal<Boolean> AWARDING_DEATH_XP = ThreadLocal.withInitial(() -> false);

	private MitePlayerDeathExperience() {}

	public static void award(ServerLevel level, Vec3 position, int amount) {
		boolean previous = AWARDING_DEATH_XP.get();
		AWARDING_DEATH_XP.set(true);
		try {
			ExperienceOrb.award(level, position, amount);
		} finally {
			if (previous) AWARDING_DEATH_XP.set(true);
			else AWARDING_DEATH_XP.remove();
		}
	}

	public static boolean isAwardingDeathXp() {
		return AWARDING_DEATH_XP.get();
	}
}
