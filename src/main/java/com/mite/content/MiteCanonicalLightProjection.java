package com.mite.content;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Explicit actual-carrier projection for R196 aqz.u / canHaveLightValue.
 *
 * <p>Identity proof: aqz:28-299 and the current MiteBlocks registrations. Numerical
 * agreement of every multi-ID candidate is checked against the 221 canonical
 * registrations in W03/light-opacity-projection-evidence.json. This class does
 * not supply guessed numbers, run a modern light/shape fallback, or claim full
 * metadata and gameplay equivalence. The current codec merges several old IDs;
 * those results deliberately retain all candidates instead of selecting one.
 */
public final class MiteCanonicalLightProjection {
	public enum Kind { EXACT_ID, SAME_LIGHT_FACTS, UNKNOWN }

	/** UNKNOWN retains the actual registry/state and a reason, with no numeric ID. */
	public record Projection(Kind kind, List<Integer> canonicalIds, String registry,
			String state, String reason) {
		public Projection {
			canonicalIds = List.copyOf(canonicalIds);
		}

		public OptionalInt exactCanonicalId() {
			return kind == Kind.EXACT_ID ? OptionalInt.of(canonicalIds.getFirst()) : OptionalInt.empty();
		}

		public boolean verifiedLightFacts() {
			return kind != Kind.UNKNOWN;
		}
	}

	private static final Map<String, List<Integer>> IDENTITIES = identities();

	private MiteCanonicalLightProjection() {}

	/** No world access, randomness, logging, mutation, or exception for an unknown state. */
	public static Projection project(BlockState state) {
		if (state == null) return unknown("<null>", "<null>", "missing_block_state");
		String key = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
		String actualState = state.toString();
		// R196 has no waterlogged metadata; apply this before every family lookup.
		if (state.hasProperty(BlockStateProperties.WATERLOGGED)
				&& state.getValue(BlockStateProperties.WATERLOGGED)) {
			return unknown(key, actualState, "waterlogged_has_no_canonical_state");
		}
		if (key.equals("minecraft:daylight_detector") && state.getValue(BlockStateProperties.INVERTED)) {
			return unknown(key, actualState, "inverted_daylight_detector_is_modern");
		}
		if (key.equals("minecraft:piston_head") && state.getValue(BlockStateProperties.SHORT)) {
			return unknown(key, actualState, "short_piston_head_has_no_verified_metadata");
		}
		// anf:15-28 permits four wall supports only, with pressed bit 8.
		if ((key.equals("minecraft:stone_button") || key.equals("minecraft:oak_button"))
				&& state.getValue(BlockStateProperties.ATTACH_FACE) != AttachFace.WALL) {
			return unknown(key, actualState, "button_floor_or_ceiling_has_no_canonical_metadata");
		}
		if (isOriginalSkull(key) && state.hasProperty(BlockStateProperties.POWERED)
				&& state.getValue(BlockStateProperties.POWERED)) {
			return unknown(key, actualState, "powered_skull_has_no_verified_metadata");
		}

		List<Integer> candidates = switch (key) {
			case "minecraft:oak_slab", "minecraft:spruce_slab", "minecraft:birch_slab", "minecraft:jungle_slab" ->
					List.of(state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 125 : 126);
			case "minecraft:stone_slab", "minecraft:smooth_stone_slab", "minecraft:sandstone_slab",
					"minecraft:cobblestone_slab", "minecraft:brick_slab", "minecraft:stone_brick_slab",
					"minecraft:nether_brick_slab", "minecraft:quartz_slab" ->
					List.of(state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 43 : 44);
			case "mite:obsidian_slab" ->
					List.of(state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 226 : 227);
			case "minecraft:furnace", "mite:furnace_cobblestone" -> lit(state, 61, 62);
			case "mite:furnace_clay" -> lit(state, 218, 219);
			case "mite:furnace_sandstone" -> lit(state, 220, 221);
			case "mite:furnace_obsidian" -> lit(state, 222, 223);
			case "mite:furnace_netherrack" -> lit(state, 224, 225);
			case "mite:furnace_hardened_clay" -> lit(state, 250, 251);
			case "minecraft:redstone_ore" -> lit(state, 73, 74);
			case "minecraft:redstone_torch", "minecraft:redstone_wall_torch" -> lit(state, 75, 76);
			case "minecraft:redstone_lamp" -> lit(state, 123, 124);
			case "minecraft:repeater" -> powered(state, 93, 94);
			case "minecraft:comparator" -> powered(state, 149, 150);
			default -> IDENTITIES.get(key);
		};
		if (candidates == null) return unknown(key, actualState, "no_verified_original_carrier");
		Kind kind = candidates.size() == 1 ? Kind.EXACT_ID : Kind.SAME_LIGHT_FACTS;
		return new Projection(kind, candidates, key, actualState,
				kind == Kind.EXACT_ID ? "explicit_original_carrier" : "merged_provenance_equal_canonical_light_facts");
	}

	private static Projection unknown(String registry, String state, String reason) {
		return new Projection(Kind.UNKNOWN, List.of(), registry, state, reason);
	}

	private static List<Integer> lit(BlockState state, int off, int on) {
		return List.of(state.getValue(BlockStateProperties.LIT) ? on : off);
	}

	private static List<Integer> powered(BlockState state, int off, int on) {
		return List.of(state.getValue(BlockStateProperties.POWERED) ? on : off);
	}

	private static boolean isOriginalSkull(String key) {
		return switch (key) {
			case "minecraft:skeleton_skull", "minecraft:wither_skeleton_skull",
					"minecraft:zombie_head", "minecraft:player_head", "minecraft:creeper_head" -> true;
			default -> false;
		};
	}

	private static void ids(Map<String, List<Integer>> map, int id, String... keys) {
		for (String key : keys) map.put(key, List.of(id));
	}

	private static void same(Map<String, List<Integer>> map, int first, int second, String... keys) {
		for (String key : keys) map.put(key, List.of(first, second));
	}

	private static Map<String, List<Integer>> identities() {
		Map<String, List<Integer>> map = new HashMap<>();
		// Only these exact keys; no class, tag, namespace, or material-name inference.
		ids(map, 0, "minecraft:air");
		ids(map, 2, "minecraft:grass_block");
		ids(map, 3, "minecraft:dirt");
		ids(map, 5, "minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:birch_planks", "minecraft:jungle_planks");
		ids(map, 6, "minecraft:oak_sapling", "minecraft:spruce_sapling", "minecraft:birch_sapling", "minecraft:jungle_sapling");
		ids(map, 7, "minecraft:bedrock");
		same(map, 8, 9, "minecraft:water");
		same(map, 10, 11, "minecraft:lava");
		ids(map, 10, "mite:nether_lava_flow");
		ids(map, 11, "mite:nether_lava_still");
		ids(map, 12, "minecraft:sand");
		ids(map, 13, "minecraft:gravel", "mite:nether_gravel");
		ids(map, 14, "minecraft:gold_ore", "mite:nether_gold_ore");
		ids(map, 15, "minecraft:iron_ore");
		ids(map, 16, "minecraft:coal_ore");
		ids(map, 17, "minecraft:oak_log", "minecraft:spruce_log", "minecraft:birch_log", "minecraft:jungle_log");
		ids(map, 18, "minecraft:oak_leaves", "minecraft:spruce_leaves", "minecraft:birch_leaves", "minecraft:jungle_leaves");
		ids(map, 19, "minecraft:sponge");
		ids(map, 20, "minecraft:glass");
		ids(map, 21, "minecraft:lapis_ore");
		ids(map, 22, "minecraft:lapis_block");
		ids(map, 23, "minecraft:dispenser");
		ids(map, 24, "minecraft:chiseled_sandstone", "minecraft:cut_sandstone", "mite:sacred_sandstone");
		ids(map, 25, "minecraft:note_block");
		ids(map, 26, "minecraft:red_bed");
		ids(map, 27, "minecraft:powered_rail");
		ids(map, 28, "minecraft:detector_rail");
		ids(map, 29, "minecraft:sticky_piston");
		ids(map, 30, "minecraft:cobweb");
		ids(map, 31, "minecraft:short_grass", "minecraft:fern");
		ids(map, 32, "minecraft:dead_bush", "mite:witherwood");
		ids(map, 33, "minecraft:piston");
		ids(map, 34, "minecraft:piston_head");
		ids(map, 36, "minecraft:moving_piston");
		ids(map, 37, "mite:flower_dandelion");
		ids(map, 38, "mite:flower_rose", "mite:flower_orchid", "mite:flower_allium", "mite:flower_tulip", "mite:flower_dahlia", "mite:flower_daisy");
		ids(map, 39, "minecraft:brown_mushroom");
		ids(map, 40, "minecraft:red_mushroom");
		ids(map, 41, "minecraft:gold_block");
		ids(map, 42, "minecraft:iron_block");
		ids(map, 46, "minecraft:tnt");
		ids(map, 47, "minecraft:bookshelf");
		ids(map, 48, "minecraft:mossy_cobblestone");
		ids(map, 49, "minecraft:obsidian");
		ids(map, 50, "minecraft:torch", "minecraft:wall_torch");
		ids(map, 51, "minecraft:fire");
		ids(map, 52, "minecraft:spawner");
		ids(map, 53, "minecraft:oak_stairs");
		ids(map, 54, "minecraft:chest");
		ids(map, 55, "minecraft:redstone_wire");
		ids(map, 56, "minecraft:diamond_ore");
		ids(map, 57, "minecraft:diamond_block");
		ids(map, 58, "minecraft:crafting_table", "mite:tool_table_flint",
				"mite:tool_table_obsidian", "mite:tool_table_obsidian_spruce", "mite:tool_table_obsidian_birch", "mite:tool_table_obsidian_jungle",
				"mite:tool_table_copper", "mite:tool_table_silver", "mite:tool_table_gold", "mite:tool_table_iron", "mite:tool_table_mithril", "mite:tool_table_adamantium", "mite:tool_table_ancient_metal");
		ids(map, 59, "minecraft:wheat");
		ids(map, 60, "minecraft:farmland");
		ids(map, 63, "minecraft:oak_sign");
		ids(map, 64, "minecraft:oak_door");
		ids(map, 65, "minecraft:ladder");
		ids(map, 66, "minecraft:rail");
		ids(map, 67, "minecraft:cobblestone_stairs");
		ids(map, 68, "minecraft:oak_wall_sign");
		ids(map, 69, "minecraft:lever");
		ids(map, 70, "minecraft:stone_pressure_plate");
		ids(map, 71, "minecraft:iron_door");
		ids(map, 72, "minecraft:oak_pressure_plate");
		ids(map, 77, "minecraft:stone_button");
		ids(map, 78, "minecraft:snow");
		ids(map, 79, "minecraft:ice");
		ids(map, 80, "minecraft:snow_block");
		ids(map, 81, "minecraft:cactus");
		ids(map, 82, "minecraft:clay");
		ids(map, 83, "minecraft:sugar_cane");
		ids(map, 84, "minecraft:jukebox");
		ids(map, 85, "minecraft:oak_fence");
		ids(map, 86, "minecraft:pumpkin", "minecraft:carved_pumpkin");
		ids(map, 87, "minecraft:netherrack");
		ids(map, 88, "minecraft:soul_sand");
		ids(map, 89, "minecraft:glowstone");
		ids(map, 90, "mite:mite_portal");
		ids(map, 91, "minecraft:jack_o_lantern");
		ids(map, 92, "minecraft:cake");
		ids(map, 95, "mite:mantle", "mite:core");
		ids(map, 96, "minecraft:oak_trapdoor");
		ids(map, 97, "minecraft:infested_stone", "minecraft:infested_cobblestone", "minecraft:infested_stone_bricks", "mite:infested_netherrack", "mite:infested_copperspine");
		ids(map, 98, "minecraft:mossy_stone_bricks", "minecraft:cracked_stone_bricks", "minecraft:chiseled_stone_bricks");
		ids(map, 99, "minecraft:brown_mushroom_block");
		ids(map, 100, "minecraft:red_mushroom_block");
		same(map, 99, 100, "minecraft:mushroom_stem");
		ids(map, 101, "minecraft:iron_bars");
		ids(map, 102, "minecraft:glass_pane");
		ids(map, 103, "minecraft:melon");
		ids(map, 104, "minecraft:pumpkin_stem", "minecraft:attached_pumpkin_stem");
		ids(map, 105, "minecraft:melon_stem", "minecraft:attached_melon_stem");
		ids(map, 106, "minecraft:vine");
		ids(map, 107, "minecraft:oak_fence_gate");
		ids(map, 108, "minecraft:brick_stairs");
		ids(map, 109, "minecraft:stone_brick_stairs");
		ids(map, 110, "minecraft:mycelium");
		ids(map, 111, "minecraft:lily_pad");
		ids(map, 113, "minecraft:nether_brick_fence");
		ids(map, 114, "minecraft:nether_brick_stairs");
		ids(map, 115, "minecraft:nether_wart");
		ids(map, 116, "minecraft:enchanting_table");
		ids(map, 117, "minecraft:brewing_stand");
		ids(map, 118, "minecraft:cauldron", "minecraft:water_cauldron");
		ids(map, 119, "minecraft:end_portal");
		ids(map, 120, "minecraft:end_portal_frame");
		ids(map, 121, "minecraft:end_stone");
		ids(map, 122, "minecraft:dragon_egg");
		ids(map, 127, "minecraft:cocoa");
		ids(map, 128, "minecraft:sandstone_stairs");
		ids(map, 129, "minecraft:emerald_ore");
		ids(map, 130, "minecraft:ender_chest");
		ids(map, 131, "minecraft:tripwire_hook");
		ids(map, 132, "minecraft:tripwire");
		ids(map, 133, "minecraft:emerald_block");
		ids(map, 134, "minecraft:spruce_stairs");
		ids(map, 135, "minecraft:birch_stairs");
		ids(map, 136, "minecraft:jungle_stairs");
		ids(map, 137, "minecraft:command_block");
		ids(map, 138, "minecraft:beacon");
		ids(map, 139, "minecraft:cobblestone_wall", "minecraft:mossy_cobblestone_wall");
		ids(map, 140, "minecraft:flower_pot", "minecraft:potted_oak_sapling", "minecraft:potted_spruce_sapling", "minecraft:potted_birch_sapling", "minecraft:potted_jungle_sapling",
				"minecraft:potted_fern", "minecraft:potted_red_mushroom", "minecraft:potted_brown_mushroom", "minecraft:potted_dead_bush", "minecraft:potted_cactus",
				"mite:potted_rose", "mite:potted_dandelion", "mite:potted_witherwood");
		ids(map, 141, "minecraft:carrots");
		ids(map, 142, "minecraft:potatoes");
		ids(map, 143, "minecraft:oak_button");
		ids(map, 144, "minecraft:skeleton_skull", "minecraft:wither_skeleton_skull",
				"minecraft:zombie_head", "minecraft:player_head", "minecraft:creeper_head");
		ids(map, 145, "mite:iron_anvil");
		ids(map, 146, "minecraft:trapped_chest");
		ids(map, 147, "minecraft:light_weighted_pressure_plate");
		ids(map, 148, "minecraft:heavy_weighted_pressure_plate");
		ids(map, 151, "minecraft:daylight_detector");
		ids(map, 152, "minecraft:redstone_block");
		ids(map, 153, "minecraft:nether_quartz_ore");
		ids(map, 154, "minecraft:hopper");
		ids(map, 155, "minecraft:chiseled_quartz_block", "minecraft:quartz_pillar");
		ids(map, 156, "minecraft:quartz_stairs");
		ids(map, 157, "minecraft:activator_rail");
		ids(map, 158, "minecraft:dropper");
		ids(map, 170, "minecraft:hay_block");
		ids(map, 172, "minecraft:terracotta");
		ids(map, 173, "minecraft:coal_block");
		ids(map, 198, "mite:runestone_adamantium");
		ids(map, 199, "mite:ancient_metal_fence");
		ids(map, 200, "mite:copper_ore");
		ids(map, 201, "mite:silver_ore");
		ids(map, 202, "mite:mithril_ore");
		ids(map, 203, "mite:adamantium_ore");
		ids(map, 204, "mite:copper_block");
		ids(map, 205, "mite:silver_block");
		ids(map, 206, "mite:mithril_block");
		ids(map, 207, "mite:adamantium_block");
		ids(map, 208, "mite:copper_door");
		ids(map, 209, "mite:silver_door");
		ids(map, 210, "mite:gold_door");
		ids(map, 211, "mite:mithril_door");
		ids(map, 212, "mite:adamantium_door");
		ids(map, 213, "mite:copper_fence");
		ids(map, 214, "mite:silver_fence");
		ids(map, 215, "mite:gold_fence");
		ids(map, 216, "mite:mithril_fence");
		ids(map, 217, "mite:adamantium_fence");
		ids(map, 228, "mite:obsidian_stairs");
		ids(map, 229, "mite:copper_anvil");
		ids(map, 230, "mite:silver_anvil");
		ids(map, 231, "mite:gold_anvil");
		ids(map, 232, "mite:mithril_anvil");
		ids(map, 233, "mite:adamantium_anvil");
		ids(map, 234, "mite:onions");
		ids(map, 235, "mite:wheat_dead");
		ids(map, 236, "mite:carrots_dead");
		ids(map, 237, "mite:potatoes_dead");
		ids(map, 238, "mite:onions_dead");
		ids(map, 239, "mite:copper_chest");
		ids(map, 240, "mite:silver_chest");
		ids(map, 241, "mite:gold_chest");
		ids(map, 242, "mite:iron_chest");
		ids(map, 243, "mite:mithril_chest");
		ids(map, 244, "mite:adamantium_chest");
		ids(map, 245, "mite:emerald_enchanting_table");
		ids(map, 246, "mite:spark");
		ids(map, 247, "mite:runestone_mithril");
		ids(map, 248, "mite:potted_orchid", "mite:potted_allium", "mite:potted_tulip", "mite:potted_dahlia", "mite:potted_daisy");
		ids(map, 249, "mite:blueberry_bush");
		ids(map, 252, "mite:ancient_metal_block");
		ids(map, 253, "mite:ancient_metal_door");
		ids(map, 254, "mite:ancient_metal_anvil");
		ids(map, 255, "mite:ancient_metal_chest");
		// Non-injective double-slab decodes (MiteStructureBlockAdapter:637-650).
		same(map, 1, 43, "minecraft:stone");
		same(map, 4, 43, "minecraft:cobblestone");
		same(map, 24, 43, "minecraft:sandstone");
		same(map, 45, 43, "minecraft:bricks");
		same(map, 98, 43, "minecraft:stone_bricks");
		same(map, 112, 43, "minecraft:nether_bricks");
		same(map, 155, 43, "minecraft:quartz_block");
		// ColorCollection:18-35,67-69 enumerates exactly these original sixteen colors.
		for (String color : List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
				"light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black")) {
			ids(map, 35, "minecraft:" + color + "_wool");
			ids(map, 159, "minecraft:" + color + "_terracotta");
			ids(map, 171, "minecraft:" + color + "_carpet");
		}
		return Map.copyOf(map);
	}
}
