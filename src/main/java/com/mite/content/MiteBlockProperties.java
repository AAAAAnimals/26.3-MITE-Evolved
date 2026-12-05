package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * Shared block-property queries used by gameplay, map rendering and reference dumps.
 *
 * <p>Light opacity and canHaveLightValue use the 221 registered R196 ID facts plus air,
 * projected through MiteCanonicalLightProjection. All ambiguous candidate IDs must agree
 * on both fields. aqz.k:697-705 preserves the existing flag for opacity 1..14, so water,
 * leaves, web and ice do not follow the false identity canHaveLightValue == (opacity == 0).
 * Unknown modern states remain explicitly unverified and use logged host compatibility
 * only in the legacy scalar interfaces; canonicalLightFacts retains Optional.empty().
 *
 * <p>Neighbor brightness uses the canonical 17-ID metadata/direction table, while rainfall
 * blocking shares MiteAiWorld's canonical override table. The remaining shape/rendering
 * helpers below still contain host adaptations; these have not been proved equivalent
 * merely by completing either light table. Their gameplay consumers require independent
 * canonical verification, including raw light propagation and height maintenance.
 */
public final class MiteBlockProperties {
	private MiteBlockProperties() {
	}

	private static final BlockPos ORIGIN = BlockPos.ZERO;

	/**
	 * 无世界代理：canonical 的这些属性在方块注册期即求值，与坐标/世界无关；本代理对任意坐标均返回空气，
	 * 使 {@code isCollisionShapeFullBlock}/{@code isRedstoneConductor} 走其默认（与坐标无关）分支。
	 */
	private static final BlockGetter NO_LEVEL = new BlockGetter() {
		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return Blocks.AIR.defaultBlockState();
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return Fluids.EMPTY.defaultFluidState();
		}

		@Override
		public int getHeight() {
			return 384;
		}

		@Override
		public int getMinY() {
			return -64;
		}
	};

	/** Registered R196 aqz.u facts; an unmapped modern state remains an explicit compatibility boundary. */
	public static int lightOpacity(BlockState state) {
		var facts = canonicalLightFacts(state);
		if (facts.isPresent()) return facts.get().opacity();
		recordUnmappedLightState(state);
		return state.getLightDampening(); // Compatibility only, never a verified canonical value.
	}

	/** aqz.k:697-705 preserves the previous flag for opacity 1..14; it is not simply opacity == 0. */
	public static boolean canHaveLightValue(BlockState state) {
		var facts = canonicalLightFacts(state);
		if (facts.isPresent()) return facts.get().canHaveLightValue();
		recordUnmappedLightState(state);
		return state.getLightDampening() == 0; // Compatibility only for an unproven state.
	}

	/** Typed canonical lookup: all possible original IDs must have identical verified scalar facts. */
	public static java.util.Optional<MiteCanonicalLightValues.Facts> canonicalLightFacts(BlockState state) {
		if (state == null) return computeCanonicalLightFacts(null);
		// Pure function of the immutable BlockState (project() has no world access/randomness), so a
		// per-state memo is exact. Hot path: height-map scans call this up to 256 times per column.
		return LIGHT_FACTS.computeIfAbsent(state, MiteBlockProperties::computeCanonicalLightFacts);
	}

	private static final java.util.Map<BlockState, java.util.Optional<MiteCanonicalLightValues.Facts>> LIGHT_FACTS =
			new java.util.concurrent.ConcurrentHashMap<>();

	private static java.util.Optional<MiteCanonicalLightValues.Facts> computeCanonicalLightFacts(BlockState state) {
		var projection = MiteCanonicalLightProjection.project(state);
		if (!projection.verifiedLightFacts() || projection.canonicalIds().isEmpty()) {
			return java.util.Optional.empty();
		}
		MiteCanonicalLightValues.Facts result = null;
		for (int canonicalId : projection.canonicalIds()) {
			var candidate = MiteCanonicalLightValues.lookup(canonicalId);
			if (candidate.isEmpty() || result != null && !result.equals(candidate.get())) {
				return java.util.Optional.empty();
			}
			result = candidate.get();
		}
		return java.util.Optional.ofNullable(result);
	}

	private static final java.util.Set<String> UNMAPPED_LIGHT_STATES = new java.util.HashSet<>();
	private static final java.util.Set<BlockState> SEEN_UNMAPPED_LIGHT_STATES =
			java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** Keep unknown-state diagnostics bounded; never crash a world tick or certify a host fallback. */
	private static void recordUnmappedLightState(BlockState state) {
		// Each state is reported at most once; skip the costly projection on repeat hits (hot path).
		if (state != null && !SEEN_UNMAPPED_LIGHT_STATES.add(state)) return;
		var projection = MiteCanonicalLightProjection.project(state);
		String key = projection.registry() + " " + projection.state();
		synchronized (UNMAPPED_LIGHT_STATES) {
			if (UNMAPPED_LIGHT_STATES.size() >= 128 || !UNMAPPED_LIGHT_STATES.add(key)) return;
		}
		com.mite.MiteMod.LOGGER.warn("[MITE] Unverified R196 light state: {} reason={}; using noncanonical host compatibility", key, projection.reason());
	}

	/** canonical {@code is_always_opaque_standard_form_cube}。 */
	public static boolean opaqueStandardFormCube(BlockState state) {
		return state.isSolidRender();
	}

	/** canonical {@code is_always_standard_form_cube}（{@code b()}）。 */
	public static boolean standardFormCube(BlockState state) {
		return state.isCollisionShapeFullBlock(NO_LEVEL, ORIGIN);
	}

	/** canonical 单-metadata 的 {@code isSolid}（实心：有碰撞体积）。 */
	public static boolean solid(BlockState state) {
		return !state.getCollisionShape(NO_LEVEL, ORIGIN).isEmpty();
	}

	/** canonical {@code is_normal_cube}。 */
	public static boolean normalCube(BlockState state) {
		return state.isRedstoneConductor(NO_LEVEL, ORIGIN) && state.isSolidRender();
	}

	/** aqz:2612-2628: any valid metadata/direction entry for the projected canonical ID. */
	public static boolean useNeighborBrightness(BlockState state) {
		return neighborBrightnessMask(state) != 0;
	}

	/** aqz:2397-2405 cached registration predicate; this is not the world overload at 2393. */
	public static boolean useNeighborBrightness(BlockState state, Direction direction) {
		int directionBit = switch (direction) {
			case UP -> 1;
			case DOWN -> 2;
			case SOUTH -> 4;
			case NORTH -> 8;
			case EAST -> 16;
			case WEST -> 32;
		};
		return (neighborBrightnessMask(state) & directionBit) != 0;
	}

	/**
	 * Exact 17-ID table from aqz registrations, BlockSlab:80-82, aqp:362-387,
	 * aof:295-307 and aoc:93-104. Host-only materials and waterlogged states have
	 * no canonical identity in this table. Slab DOUBLE projects to IDs 43/125/226,
	 * whose cached entries are false. Stairs use metadata, never host shape.
	 */
	private static int neighborBrightnessMask(BlockState state) {
		return NEIGHBOR_BRIGHTNESS.computeIfAbsent(state, MiteBlockProperties::computeNeighborBrightnessMask);
	}

	private static final java.util.Map<BlockState, Integer> NEIGHBOR_BRIGHTNESS =
			new java.util.concurrent.ConcurrentHashMap<>();

	private static int computeNeighborBrightnessMask(BlockState state) {
		if (state.hasProperty(BlockStateProperties.WATERLOGGED)
				&& state.getValue(BlockStateProperties.WATERLOGGED)) return 0;
		var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		int profile = switch (id.toString()) {
			case "minecraft:stone_slab", "minecraft:smooth_stone_slab",
					"minecraft:sandstone_slab", "minecraft:cobblestone_slab",
					"minecraft:brick_slab", "minecraft:stone_brick_slab",
					"minecraft:nether_brick_slab", "minecraft:quartz_slab",
					"minecraft:oak_slab", "minecraft:spruce_slab",
					"minecraft:birch_slab", "minecraft:jungle_slab",
					"mite:obsidian_slab" -> 1;
			case "minecraft:oak_stairs", "minecraft:cobblestone_stairs",
					"minecraft:brick_stairs", "minecraft:stone_brick_stairs",
					"minecraft:nether_brick_stairs", "minecraft:sandstone_stairs",
					"minecraft:spruce_stairs", "minecraft:birch_stairs",
					"minecraft:jungle_stairs", "minecraft:quartz_stairs",
					"mite:obsidian_stairs" -> 2;
			case "minecraft:farmland", "minecraft:enchanting_table",
					"mite:emerald_enchanting_table" -> 3;
			default -> 0;
		};
		if (profile == 1) {
			return switch (state.getValue(SlabBlock.TYPE)) {
				case BOTTOM -> 61;
				case TOP -> 62;
				case DOUBLE -> 0;
			};
		}
		if (profile == 2) {
			int solidHorizontal = switch (state.getValue(StairBlock.FACING)) {
				case EAST -> 16;
				case WEST -> 32;
				case SOUTH -> 4;
				case NORTH -> 8;
				default -> throw new IllegalStateException("Nonhorizontal canonical stair: " + state);
			};
			int solidVertical = state.getValue(StairBlock.HALF) == Half.TOP ? 1 : 2;
			return 63 & ~solidHorizontal & ~solidVertical;
		}
		return profile == 3 ? 61 : 0;
	}

	/** canonical {@code isLiquid()}。 */
	public static boolean liquid(BlockState state) {
		return state.liquid();
	}

	/** aqz:2196-2198 and registered subclass overrides; share the canonical rain-query root. */
	public static boolean blocksPrecipitation(BlockState state) {
		return MiteAiWorld.blocksPrecipitation(state);
	}

	/** canonical {@code blocksFluids(metadata)}（默认式，{@code aqz:2204-2206}）。 */
	public static boolean blocksFluids(BlockState state) {
		return solid(state);
	}

	/** canonical {@code block.d()}（渲染类型 int；现代仅区分 MODEL/INVISIBLE）。 */
	public static int renderType(BlockState state) {
		return state.getRenderShape() == RenderShape.MODEL ? 0 : 1;
	}
}
