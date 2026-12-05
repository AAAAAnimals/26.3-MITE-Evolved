package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/** Drop placement for the default R196 nn.java:1919-1937 overloads. */
public final class MiteMobLoot {
	private MiteMobLoot() {
	}

	public static void dropAtHalfHeight(ServerLevel level, Mob mob, ItemLike item) {
		dropAtHalfHeight(level, mob, new ItemStack(item));
	}

	public static void dropAtHalfHeight(ServerLevel level, Mob mob, ItemStack stack) {
		mob.spawnAtLocation(level, stack, mob.getBbHeight() * 0.5F);
	}
}
