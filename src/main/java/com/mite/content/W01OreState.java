package com.mite.content;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** apr:12-18,92-109: persisted metadata mask 1, shared with BlockGoldOre's placed bit. */
public final class W01OreState {
	private W01OreState() {}

	public static final BooleanProperty PLACED = MiteNetherGoldOreBlock.PLACED;

	public static boolean isAprOre(Identifier id) {
		if (id.getNamespace().equals("minecraft")) {
			return switch (id.getPath()) {
				case "gold_ore", "iron_ore", "coal_ore", "lapis_ore", "diamond_ore", "emerald_ore", "nether_quartz_ore" -> true;
				default -> false;
			};
		}
		if (id.getNamespace().equals("mite")) {
			return switch (id.getPath()) {
				case "copper_ore", "silver_ore", "mithril_ore", "adamantium_ore" -> true;
				default -> false;
			};
		}
		return false;
	}

	public static boolean isPlaced(BlockState state) {
		return state.hasProperty(PLACED) && state.getValue(PLACED);
	}
}
