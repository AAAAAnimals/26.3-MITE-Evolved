package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.redstone.Orientation;

/** Moving/stationary identity for apd/ape. FluidState remains available to the renderer. */
public final class MiteNetherLavaBlock extends LiquidBlock {
	public MiteNetherLavaBlock(Properties properties) { super(Fluids.LAVA, properties); }
	@Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.is(MiteBlocks.NETHER_LAVA_FLOW))
			new MiteNetherWorldAdapter(level).tickLavaScheduled(pos.getX(), pos.getY(), pos.getZ());
	}
	// ServerLevel:529-535 ticks fluids separately. Keep a single invocation through LavaFluid.
	@Override protected boolean isRandomlyTicking(BlockState state) { return false; }
	@Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) { }
	public static void randomTickStillLava(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		// ape:31-61: world RNG is separate from the supplied tick RNG; caller supplies stationary identity.
		int x = pos.getX(), y = pos.getY(), z = pos.getZ();
		int rarity = level.dimensionType().hasSkyLight() ? 16 + y : 16;
		if (level.getRandom().nextInt(rarity) == 0 && level.getEntitiesOfClass(MiteFireElemental.class,
				new net.minecraft.world.phys.AABB(pos).inflate(16.0, 16.0, 16.0)).size() < 2) {
			boolean spawn = false;
			if (level.dimension() == Level.NETHER && !lavaMaterial(level.getBlockState(pos.below()))
					&& lavaMaterial(state) && level.isEmptyBlock(pos.above()) && level.getRandom().nextInt(4) == 0) {
				if (!fullLava(state, false)) spawn = playerNearby(level, x + 0.5F, y + 0.5F, z + 0.5F, 64.0);
				else if (level.getRandom().nextInt(4) == 0) spawn = playerNearby(level, x + 0.5F, y + 0.5F, z + 0.5F, 16.0);
			}
			if (!spawn && level.getRandom().nextInt(16) == 0) {
				spawn = fullLava(level.getBlockState(pos.above()), true)
						&& level.isEmptyBlock(pos.above(2)) && level.isEmptyBlock(pos.above(3))
						&& playerNearby(level, x + 0.5F, y + 0.5F, z + 0.5F, 16.0);
			}
			if (spawn) {
				MiteFireElemental elemental = new MiteFireElemental(MiteEntities.FIRE_ELEMENTAL, level);
				elemental.setPos(x + 0.5F, y + 0.1F, z + 0.5F);
				elemental.setYRot(0.0F);
				elemental.setXRot(0.0F);
				level.addFreshEntity(elemental);
			}
		}
		// ape:63-95: fire walks upward, then uses the separate zero-height three-candidate branch.
		int steps = random.nextInt(3);
		for (int i = 0; i < steps; i++) {
			x += random.nextInt(3) - 1;
			y++;
			z += random.nextInt(3) - 1;
			BlockPos at = new BlockPos(x, y, z);
			BlockState block = level.getBlockState(at);
			if (block.isAir()) {
				if (catchesFire(level, at.west()) || catchesFire(level, at.east()) || catchesFire(level, at.north())
						|| catchesFire(level, at.south()) || catchesFire(level, at.below()) || catchesFire(level, at.above())) {
					level.setBlock(at, Blocks.FIRE.defaultBlockState(), 3);
					return;
				}
			} else if (MiteBlockSolidity.isSolid(block)) return;
		}
		if (steps == 0) {
			int originX = x, originZ = z;
			for (int i = 0; i < 3; i++) {
				x = originX + random.nextInt(3) - 1;
				z = originZ + random.nextInt(3) - 1;
				BlockPos below = new BlockPos(x, y, z);
				if (level.isEmptyBlock(below.above()) && catchesFire(level, below))
					level.setBlock(below.above(), Blocks.FIRE.defaultBlockState(), 3);
			}
		}
	}
	private static boolean lavaMaterial(BlockState state) {
		return state.is(MiteBlocks.NETHER_LAVA_STILL) || state.is(MiteBlocks.NETHER_LAVA_FLOW) || state.is(Blocks.LAVA);
	}
	private static boolean fullLava(BlockState state, boolean includeMoving) {
		if (!state.hasProperty(LEVEL) || state.getValue(LEVEL) != 0) return false;
		return state.is(MiteBlocks.NETHER_LAVA_STILL) || includeMoving && (state.is(MiteBlocks.NETHER_LAVA_FLOW) || state.is(Blocks.LAVA));
	}
	private static boolean playerNearby(ServerLevel level, double x, double y, double z, double range) {
		// abw:5072-5082/uf:2253-2259. The excluded tournament anti-cheat system is not ported.
		for (var player : level.players()) {
			if (!player.getName().getString().equals("Dedicated_Server") && player.distanceToSqr(x, y, z) <= range * range) return true;
		}
		return false;
	}
	private static final java.util.Set<String> FIRE_MATERIALS = java.util.Set.of("leather", "d", "b", "tree_leaves", "k", "l",
			"m", "n", "r", "u", "z", "B", "F", "paper", "manure", "coal", "feather", "gunpowder", "slime", "dye", "silk", "vinyl");
	private static final java.util.Map<String, Boolean> CATCHES_FIRE = fireMaterials();
	private static java.util.Map<String, Boolean> fireMaterials() {
		java.util.Map<Integer, String> materials = new java.util.HashMap<>();
		readTable("r196_block_props.tsv", row -> {
			if (row.length > 2 && row[2].startsWith("akc.")) materials.put(Integer.parseInt(row[0]), row[2].substring(4));
		});
		java.util.Map<String, Boolean> mapped = new java.util.HashMap<>();
		readTable("port_to_r196_ids.tsv", row -> {
			if (row.length > 4 && row[1].equals("block")) {
				String material = row[4].startsWith("akc.") ? row[4].substring(4) : materials.get(Integer.parseInt(row[2]));
				mapped.put(row[0], material != null && FIRE_MATERIALS.contains(material));
			}
		});
		return java.util.Map.copyOf(mapped);
	}
	private static void readTable(String name, java.util.function.Consumer<String[]> consumer) {
		try (var input = MiteNetherLavaBlock.class.getResourceAsStream("/data/mite/reference/" + name)) {
			if (input == null) throw new IllegalStateException("Missing R196 material table: " + name);
			try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8))) {
				String line;
				while ((line = reader.readLine()) != null) if (!line.isEmpty() && !line.startsWith("#")) consumer.accept(line.split("\t", -1));
			}
		} catch (java.io.IOException ex) { throw new IllegalStateException("Cannot read R196 material table: " + name, ex); }
	}
	private static boolean catchesFire(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof MiteFlowerBlock) return true; // ane material akc.k
		return CATCHES_FIRE.getOrDefault(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), false);
	}
	@Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
		// apd.a:291-295. Stationary lava does not schedule a moving update on placement.
		if (!harden(state, level, pos) && state.is(MiteBlocks.NETHER_LAVA_FLOW))
			level.scheduleTick(pos, this, level.dimension() == Level.NETHER ? 10 : 30);
	}
	@Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
			BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		// Do not schedule modern FlowingFluid updates for R196 moving/stationary blocks.
		return state;
	}
	@Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
			Orientation orientation, boolean moved) {
		if (!harden(state, level, pos) && state.is(MiteBlocks.NETHER_LAVA_STILL)) {
			// ape.k:24-27, preserving metadata and flags2.
			level.setBlock(pos, MiteBlocks.NETHER_LAVA_FLOW.defaultBlockState().setValue(LEVEL, state.getValue(LEVEL)), 2);
			level.scheduleTick(pos, MiteBlocks.NETHER_LAVA_FLOW, level.dimension() == Level.NETHER ? 10 : 30);
		}
	}
	private static boolean harden(BlockState state, Level level, BlockPos pos) {
		if (!(level instanceof ServerLevel server)) return false;
		// apc:356-379 / abw:5966-5976. No modern basalt conversion.
		for (Direction direction : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP}) {
			if (level.getBlockState(pos.relative(direction)).is(Blocks.WATER)) {
				// abw:5972 fires lava_mixing_with_water BEFORE the block is replaced (abw:5973-5977); keep that order.
				MiteLavaMixingFXPayload.broadcast(server, pos);
				boolean scheduled = MiteScheduledBlockChange.isScheduledToBecome(server, pos, MiteBlocks.NETHER_LAVA_FLOW, -1);
				level.setBlock(pos, (state.getValue(LEVEL) == 0 && !scheduled ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState(), 3);
				return true;
			}
		}
		return false;
	}
}
