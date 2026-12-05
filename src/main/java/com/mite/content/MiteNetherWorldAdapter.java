package com.mite.content;

import java.util.Random;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LiquidBlock;

/**
 * World bridge for the non-structure portion of R196 {@code aep.a:328-414}.
 *
 * <p>Canonical ids are deliberately decoded here rather than by registry id.
 * The fortress callback is bound to the live {@link net.minecraft.server.level.ServerLevel}
 * store and executes after structure preparation, preserving the first RNG
 * consumer ordering in {@code aep.a}.</p>
 */
public final class MiteNetherWorldAdapter implements MiteNetherDecoration.World, MiteStructurePlacementWorld {

	private final WorldGenLevel level;
	private int immediateLavaDepth;

	/** js:1056 uses world.s for nested updates, not the caller's aep.i.
	 * During generation this is the region RNG, never the live ticking ServerLevel RNG. */
	private Random worldRandom() {
		var source = level.getRandom();
		return new Random() {
			@Override public int nextInt(int bound) { return source.nextInt(bound); }
			@Override public int nextInt() { return source.nextInt(); }
			@Override public long nextLong() { return source.nextLong(); }
			@Override public float nextFloat() { return source.nextFloat(); }
			@Override public double nextDouble() { return source.nextDouble(); }
			@Override public boolean nextBoolean() { return source.nextBoolean(); }
		};
	}

	public MiteNetherWorldAdapter(WorldGenLevel level) {
		this.level = level;
	}


	private boolean outsideWriteRange(int y) {
		return level instanceof net.minecraft.server.level.ServerLevel
				? level.isOutsideBuildHeight(y) : y < 0 || y >= 128;
	}

	@Override
	public int block(int x, int y, int z) {
		if (outsideWriteRange(y)) return 0;
		BlockState state = level.getBlockState(new BlockPos(x, y, z));
		if (state.isAir()) return 0;
		if (state.is(Blocks.NETHERRACK)) return 87;
		if (state.is(MiteBlocks.INFESTED_NETHERRACK)) return 97;
		if (state.is(Blocks.NETHER_BRICKS)) return 112;
		if (state.is(Blocks.NETHER_BRICK_FENCE)) return 113;
		if (state.is(Blocks.NETHER_BRICK_STAIRS)) return 114;
		if (state.is(Blocks.NETHER_WART)) return 115;
		if (state.is(Blocks.CHEST)) return 54;
		if (state.is(Blocks.SPAWNER)) return 52;
		if (state.is(Blocks.LILY_PAD)) return 111;
		if (state.is(Blocks.SOUL_SAND)) return 88;
		if (state.is(MiteBlocks.NETHER_LAVA_FLOW)) return 10;
		if (state.is(MiteBlocks.NETHER_LAVA_STILL)) return 11;
		// NF-002：Terrain codec 把 canonical 11 写成 vanilla lava；flow/still 现由 MiteChunkBlockCodec 单射还原
		// （LEVEL>0 或 FALLING ⇒ 10 lava_flow，LEVEL==0 ⇒ 11 lava_still），不再在此硬编码。
		if (state.is(Blocks.LAVA)) return MiteChunkBlockCodec.r196IdOf(state);
		if (state.is(Blocks.FIRE)) return 51;
		if (state.is(Blocks.GLOWSTONE)) return 89;
		if (state.is(MiteBlocks.NETHER_GRAVEL)) return 13;
		if (state.is(Blocks.GRAVEL)) return 13;
		if (state.is(Blocks.NETHER_QUARTZ_ORE)) return 153;
		if (state.is(Blocks.GOLD_ORE)) return 14;
		if (state.is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
				net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "nether_gold_ore")))) return 14;
		if (state.is(Blocks.BROWN_MUSHROOM)) return 39;
		if (state.is(Blocks.DEAD_BUSH)) return 32;
		if (state.is(MiteBlocks.WITHERWOOD)) return 32;
		if (state.is(Blocks.OAK_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
				|| state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.JUNGLE_LEAVES)) return 18;
		if (state.is(MiteBlocks.MANTLE) || state.is(MiteBlocks.CORE)) return 95;
		return Integer.MAX_VALUE;
	}

	@Override
	public void set(int x, int y, int z, int id, int metadata) {
		set(x, y, z, id, metadata, 2);
	}

	@Override
	public boolean liquid(int x, int y, int z) {
		BlockState state = level.getBlockState(new BlockPos(x, y, z));
		return state.is(MiteBlocks.NETHER_LAVA_FLOW) || state.is(MiteBlocks.NETHER_LAVA_STILL)
				|| state.is(Blocks.LAVA) || state.is(Blocks.WATER);
	}

	@Override
	public void fortressLavaImmediately(Random random, int x, int y, int z) {
		tickLavaImmediately(random, x, y, z);
	}

	@Override
	public void fortressChest(Random random, int x, int y, int z, int rolls, String facing, int orientation) {
		BlockPos pos = new BlockPos(x, y, z);
		if (level.getBlockState(pos).is(Blocks.CHEST)) return; // ait:650
		net.minecraft.core.Direction direction = net.minecraft.core.Direction.valueOf(facing);
		// EnumDirection.adjustForCoordBaseMode:175-193; this is not a conventional rotation.
		direction = switch (orientation) {
			case 0 -> direction.getAxis() == net.minecraft.core.Direction.Axis.Z ? direction.getOpposite() : direction;
			case 1 -> switch (direction) {
				case NORTH -> net.minecraft.core.Direction.WEST; case SOUTH -> net.minecraft.core.Direction.EAST;
				case WEST -> net.minecraft.core.Direction.NORTH; case EAST -> net.minecraft.core.Direction.SOUTH;
				default -> direction;
			};
			case 3 -> switch (direction) {
				case NORTH -> net.minecraft.core.Direction.EAST; case SOUTH -> net.minecraft.core.Direction.WEST;
				case WEST -> net.minecraft.core.Direction.NORTH; case EAST -> net.minecraft.core.Direction.SOUTH;
				default -> direction;
			};
			default -> direction;
		};
		level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, direction), 2);
		if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
			MiteStructureChestLoot.generate(random, MiteNetherFortressLoot.CONTENTS, new MiteStructureChestLoot.Inventory() {
				private net.minecraft.world.item.ItemStack stack;
				@Override public int size() { return chest.getContainerSize(); }
				@Override public boolean signatureAdded(MiteStructureChestLoot.Entry entry) { return false; }
				@Override public void addSignature(MiteStructureChestLoot.Entry entry) {
					throw new IllegalStateException("No signatures in R196 fortress table");
				}
				@Override public void prepare(MiteStructureChestLoot.Entry entry, int count, boolean damage) {
					String key = entry.canonicalItem();
					String namespace = key.equals("diamond_shard") || key.equals("copper_horse_armor") ? "mite" : "minecraft";
					var id = net.minecraft.resources.Identifier.fromNamespaceAndPath(namespace, key);
					// Unresolved -> skip the slot (Random already consumed) instead of crashing generation.
					var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id).orElse(null);
					if (item == null) { stack = null; return; }
					stack = new net.minecraft.world.item.ItemStack(item, count);
					if (damage) MiteUnderworldItems.applyRandomItemStackDamageForChest(stack);
				}
				@Override public void write(int slot) { if (stack != null) chest.setItem(slot, stack); }
			}, rolls, false, 0, y);
		}
	}

	/** ahb:59-63 generation state only; abn runtime spawning still requires separate parity review. */
	@Override
	public void fortressBlazeSpawner(int x, int y, int z) {
		BlockPos pos = new BlockPos(x, y, z);
		level.setBlock(pos, Blocks.SPAWNER.defaultBlockState(), 2);
		if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.SpawnerBlockEntity spawner) {
			// R196 ahb/td: fortress spawners produce the MITE Blaze variant.
			spawner.setEntityId(net.minecraft.world.entity.EntityTypes.BLAZE, level.getRandom());
			spawner.setChanged();
		}
	}

	@Override
	public void set(int x, int y, int z, int id, int metadata, int flags) {
		if (outsideWriteRange(y)) return;
		BlockPos pos = new BlockPos(x, y, z);
		BlockState state = switch (id) {
			case 0 -> Blocks.AIR.defaultBlockState();
			case 97 -> {
				if (metadata != 3) throw new IllegalArgumentException("Nether monster egg requires aqs metadata 3: " + metadata);
				yield MiteBlocks.INFESTED_NETHERRACK.defaultBlockState();
			}
			case 10, 11 -> (id == 10 ? MiteBlocks.NETHER_LAVA_FLOW : MiteBlocks.NETHER_LAVA_STILL)
				.defaultBlockState().setValue(LiquidBlock.LEVEL, Math.max(0, Math.min(15, metadata)));
			case 112 -> Blocks.NETHER_BRICKS.defaultBlockState();
			// R196 aoh has no stored connections: the four arms are queried from the live world
			// (aoh:28-47,54-89); reproduce that query before the state is written.
			case 113 -> withFenceConnections(pos, Blocks.NETHER_BRICK_FENCE.defaultBlockState());
			// R196 aqp:60-118: 0 east, 1 west, 2 south, 3 north; bit4 top half.
			case 114 -> Blocks.NETHER_BRICK_STAIRS.defaultBlockState()
					.setValue(net.minecraft.world.level.block.StairBlock.FACING, switch (metadata & 3) {
						case 0 -> net.minecraft.core.Direction.EAST;
						case 1 -> net.minecraft.core.Direction.WEST;
						case 2 -> net.minecraft.core.Direction.SOUTH;
						default -> net.minecraft.core.Direction.NORTH;
					})
					.setValue(net.minecraft.world.level.block.StairBlock.HALF, (metadata & 4) == 0
							? net.minecraft.world.level.block.state.properties.Half.BOTTOM
							: net.minecraft.world.level.block.state.properties.Half.TOP);
			case 115 -> Blocks.NETHER_WART.defaultBlockState()
					.setValue(net.minecraft.world.level.block.NetherWartBlock.AGE, metadata);
			case 13 -> metadata == 2 ? MiteBlocks.NETHER_GRAVEL.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
			case 4 -> Blocks.COBBLESTONE.defaultBlockState();
			case 14 -> (metadata & 2) != 0
					? net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
							net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "nether_gold_ore")).defaultBlockState()
							.setValue(MiteNetherGoldOreBlock.PLACED, (metadata & 1) != 0)
					: Blocks.GOLD_ORE.defaultBlockState();
			case 153 -> Blocks.NETHER_QUARTZ_ORE.defaultBlockState();
			case 32 -> {
				yield metadata == 1 ? MiteBlocks.WITHERWOOD.defaultBlockState() : Blocks.DEAD_BUSH.defaultBlockState();
			}
			case 39 -> Blocks.BROWN_MUSHROOM.defaultBlockState();
			case 51 -> Blocks.FIRE.defaultBlockState();
			case 88 -> Blocks.SOUL_SAND.defaultBlockState();
			case 89 -> Blocks.GLOWSTONE.defaultBlockState();
			case 95 -> MiteBlocks.MANTLE.defaultBlockState();
			default -> throw new IllegalArgumentException("Unmapped R196 Nether block id: " + id + ":" + metadata);
		};
		BlockState previous = level.getBlockState(pos);
		boolean written = level.setBlock(pos, state, flags);
		// ProtoChunk writes do not call Block.onPlace. apd.a schedules the newly
		// added moving liquid; afj's world.d switches that schedule to recursion.
		if (written && level instanceof net.minecraft.server.level.WorldGenRegion
				&& id == 10 && !previous.is(MiteBlocks.NETHER_LAVA_FLOW))
			scheduleLavaTick(x, y, z, level.getLevel().dimension() == net.minecraft.world.level.Level.NETHER ? 10 : 30);
		// R196 recomputes the fence arms from the live world on every query, so a neighbour
		// written later (the wall it attaches to, a cleared or solidified cell) changes the
		// shape at once. ProtoChunk writes never run FenceBlock.updateShape: reconnect the four
		// touching fences here. Local only -- never a region scan.
		if (written) refreshAdjacentFences(pos, flags);
	}

	/**
	 * R196 {@code aoh:28-47,54-89} (both {@code getCollisionBounds} and
	 * {@code setBlockBoundsBasedOnStateAndNeighbors}) reads the four horizontal neighbours on
	 * every call and never stores the result; {@code aoh.d:88-90} routes the query through
	 * {@code aqz.doesBlockConnectWithFence:2278-2281} -> {@code Block.connectsWithFence}.
	 * The host keeps the four arms in the blockstate and only recomputes them in
	 * {@code FenceBlock.getStateForPlacement:71-89} / {@code updateShape:92-114}, neither of
	 * which {@code WorldGenRegion.setBlock:324-359} calls. The canonical query is therefore
	 * reproduced here with the host's own rule, verbatim the call {@code updateShape} makes
	 * (so a generated fence and a later neighbour update agree), and the arm geometry itself
	 * is identical: {@code CrossCollisionBlock.makeShapes:48-64} with
	 * {@code FenceBlock(4,16,4,16,24)} yields post 6/16..10/16 and arms 0..10/16, exactly the
	 * R196 bounds for the same four booleans.
	 *
	 * <p>One place where the two rules genuinely disagree must be handled explicitly. R196
	 * asks the block constant {@code is_always_solid_opaque_standard_form_cube}
	 * ({@code aqz:446-450}), and stairs answer false ({@code aqp:386-388}); the host asks
	 * whether the facing side is a full 1x1 face, and a stair's back face is exactly that --
	 * the slab edge (y 0..8) and the step's back face (y 8..16) meet in the same plane
	 * ({@code StairBlock:32-34}), and an inner corner has two such faces. So
	 * {@code isFaceSturdy} alone would tie a fence to a stair, which R196 never does; stairs
	 * are excluded below and still connect through the fence/gate branches. Everything else
	 * the structure can place beside a fence agrees: bricks/netherrack/glowstone/ores (both
	 * true), soul sand (true -- its support shape is a full block, {@code SoulSandBlock:25-26}),
	 * chest ({@code ChestBlock:64} 14/16 -> false; R196 {@code aoe} -> false), and
	 * spawner/air/fire/wart/plants (both false).
	 */
	private BlockState withFenceConnections(BlockPos pos, BlockState state) {
		if (!(state.getBlock() instanceof FenceBlock fence)) return state;
		BlockState connected = state;
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos neighbourPos = pos.relative(direction);
			BlockState neighbour = level.getBlockState(neighbourPos);
			// R196's constant, not "is this side full": a stair's back face is a full 1x1 and
			// would otherwise be connected (aqp:386-388 keeps stairs out).
			boolean faceSolid = !(neighbour.getBlock() instanceof StairBlock)
					&& neighbour.isFaceSturdy(level, neighbourPos, direction.getOpposite());
			connected = connected.setValue(
					CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(direction),
					fence.connectsTo(neighbour, faceSolid, direction.getOpposite()));
		}
		return connected;
	}

	/** Applies the same canonical live query to fences already in the world that touch the
	 * position just written, so order of placement cannot leave a stale arm behind. */
	private void refreshAdjacentFences(BlockPos pos, int flags) {
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			BlockPos neighbourPos = pos.relative(direction);
			BlockState neighbour = level.getBlockState(neighbourPos);
			if (!(neighbour.getBlock() instanceof FenceBlock)) continue;
			BlockState connected = withFenceConnections(neighbourPos, neighbour);
			if (connected != neighbour) level.setBlock(neighbourPos, connected, flags);
		}
	}

	private void scheduleLavaTick(int x, int y, int z, int delay) {
		BlockPos pos = new BlockPos(x, y, z);
		if (immediateLavaDepth > 0) {
			// js:1052-1059: immediate ticks require the complete radius8 area.
			if (y + 8 < 0 || y - 8 >= 256) return; // abw.checkChunksExist:978 (overlap, not containment)
			for (int cx = (x - 8) >> 4; cx <= (x + 8) >> 4; cx++)
				for (int cz = (z - 8) >> 4; cz <= (z + 8) >> 4; cz++)
					if (!level.hasChunk(cx, cz)) return;
			if (block(x, y, z) == 10) tickLava(worldRandom(), x, y, z);
		} else level.scheduleTick(pos, MiteBlocks.NETHER_LAVA_FLOW, delay);
	}

	public void tickLavaScheduled(int x, int y, int z) {
		tickLava(worldRandom(), x, y, z);
	}

	@Override
	public void fortress(Random random, int chunkX, int chunkZ) {
		// aep:326 / ain.a:36-50: place starts prepared at aep.d:190 against
		// this population clip with the same Random.
		MiteNetherFortressBinding.populate(level.getLevel(), this, random, chunkX, chunkZ);
	}

	@Override
	public void tickLavaImmediately(Random random, int x, int y, int z) {
		immediateLavaDepth++;
		try { tickLava(random, x, y, z); }
		finally { immediateLavaDepth--; }
	}

	private void tickLava(Random random, int x, int y, int z) {
		MiteNetherLava.tick(lavaWorld(), random, x, y, z);
	}

	/** Let a detached native lava column enter the same freefall path as R196 lava. */
	public static boolean tryNativeLavaFreefall(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
		if (level.isOutsideBuildHeight(pos.getY() - 1)) return false;
		return MiteNetherLava.freefall(new MiteNetherWorldAdapter(level).lavaWorld(),
				pos.getX(), pos.getY(), pos.getZ());
	}

	private MiteNetherLava.World lavaWorld() {
		return new MiteNetherLava.World() {
			private BlockPos p(int xx, int yy, int zz) { return new BlockPos(xx, yy, zz); }
			@Override public int block(int xx, int yy, int zz) { return MiteNetherWorldAdapter.this.block(xx, yy, zz); }
			@Override public int metadata(int xx, int yy, int zz) {
				BlockState s = level.getBlockState(p(xx, yy, zz));
				return s.hasProperty(LiquidBlock.LEVEL) ? s.getValue(LiquidBlock.LEVEL) : 0;
			}
			@Override public boolean air(int xx, int yy, int zz) { return level.isEmptyBlock(p(xx, yy, zz)); }
			@Override public boolean water(int xx, int yy, int zz) { return level.getFluidState(p(xx, yy, zz)).is(net.minecraft.world.level.material.Fluids.WATER); }
			@Override public boolean blocksFluids(int xx, int yy, int zz) { return MiteBlockFluids.blocksFluids(level.getBlockState(p(xx, yy, zz))); }
			@Override public boolean hellWorld() { return level.getLevel().dimension() == net.minecraft.world.level.Level.NETHER; }
			@Override public boolean flowsQuickly() { return level.getLevel().dimension() == net.minecraft.world.level.Level.NETHER; }
			@Override public double nearestPlayerDistanceSquared(int xx, int zz) {
				// WorldGenLevel is a WorldGenRegion during population.  R196 abw's
				// getDistanceSqToNearestPlayer still sees the owning server world;
				// testing the wrapper itself silently disabled the <256 branch.
				var server = level.getLevel(); // ServerLevelAccessor.getLevel(): ServerLevel
				double nearest = Double.MAX_VALUE;
				for (net.minecraft.server.level.ServerPlayer player : server.players()) {
					double dx = xx - player.getBlockX(), dz = zz - player.getBlockZ();
					double distance = dx * dx + dz * dz;
					if (distance < nearest) nearest = distance;
				}
				return nearest > 65536.0 ? Double.MAX_VALUE : nearest;
			}
			@Override public void set(int xx, int yy, int zz, int id, int metadata, int flags) { MiteNetherWorldAdapter.this.set(xx, yy, zz, id, metadata, flags); }
			@Override public void remove(int xx, int yy, int zz) { set(xx, yy, zz, 0, 0, 3); }
			@Override public void setMetadata(int xx, int yy, int zz, int metadata, int flags) { set(xx, yy, zz, 10, metadata, flags); }
			@Override public void scheduleTick(int xx, int yy, int zz, int delay) { scheduleLavaTick(xx, yy, zz, delay); }
			@Override public void notifyNeighbors(int xx, int yy, int zz) { level.updateNeighborsAt(p(xx, yy, zz), MiteBlocks.NETHER_LAVA_FLOW); }
			@Override public void setDefault(int xx, int yy, int zz, int id) { set(xx, yy, zz, id, 0, 3); }
			@Override public void scheduleChange(int xx, int yy, int zz, int from, int to, int metadata, int delay) { schedule(xx, yy, zz, to, metadata, delay); }
			@Override public void convertWaterToCobblestone(int xx, int yy, int zz) { set(xx, yy, zz, 4, 0, 3); }
			@Override public void mixingEffect(int xx, int yy, int zz) {
				MiteLavaMixingFXPayload.broadcast(level.getLevel(), p(xx, yy, zz));
			}
			private void schedule(int xx, int yy, int zz, int to, int metadata, int delay) {
				MiteScheduledBlockChange.schedule(level.getLevel(), p(xx, yy, zz), MiteBlocks.NETHER_LAVA_FLOW,
						(to == 11 ? MiteBlocks.NETHER_LAVA_STILL : MiteBlocks.NETHER_LAVA_FLOW).defaultBlockState(), metadata, delay);
			}
		};
	}

	@Override
	public void mushroom(Random random, int x, int y, int z) {
		// aff:15-25: Y is drawn first; out-of-range Y consumes no X/Z draws.
		// Brown apj is not ane, hence 64 attempts. abw.isOutdoors returns false in Nether.
		for (int attempt = 0; attempt < 64; attempt++) {
			int yy = y + random.nextInt(4) - random.nextInt(4);
			if (yy < 0 || yy > 255) continue;
			int xx = x + random.nextInt(8) - random.nextInt(8);
			int zz = z + random.nextInt(8) - random.nextInt(8);
			if (block(xx, yy, zz) != 0 || yy >= 127) continue;
			BlockPos pos = new BlockPos(xx, yy, zz);
			BlockState below = level.getBlockState(pos.below());
			// apj.isLegalOn:124-135 permits aqz.K regardless of metadata;
			// aoo:82-106 maps metadata 2 to the separately registered Nether gravel.
			if (!(below.is(Blocks.STONE) || below.is(Blocks.GRAVEL) || below.is(MiteBlocks.NETHER_GRAVEL)
					|| below.is(Blocks.DIRT) || below.is(Blocks.FARMLAND) || below.is(Blocks.MYCELIUM))) continue;
			// BlockPlant:31-45, apk:39-41; non-overworld combined light has no sky component.
			if (level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) <= 13)
				set(xx, yy, zz, 39, 0);
		}
	}

	@Override
	public void deadBush(Random random, int x, int y, int z) {
		// afc:13-29: Nether metadata is 1 (witherwood); each attempt draws
		// X/Y/Z in that order after descending through air/leaves. ant:15-21
		// permits witherwood only on Nether gravel and does not require open sky.
		while ((block(x, y, z) == 0 || block(x, y, z) == 18) && y > 0) y--;
		for (int attempt = 0; attempt < 4; attempt++) {
			int xx = x + random.nextInt(8) - random.nextInt(8);
			int yy = y + random.nextInt(4) - random.nextInt(4);
			int zz = z + random.nextInt(8) - random.nextInt(8);
			if (block(xx, yy, zz) == 0 && block(xx, yy - 1, zz) == 13)
				set(xx, yy, zz, 32, 1);
		}
	}

	@Override
	public void vein(Random random, int x, int y, int z, int id, int metadata, int size, int target) {
		if (target != 87) throw new IllegalArgumentException("R196 Nether vein target is not netherrack: " + target);
		// afq.generate:75: world.f(...) && world.a(...) == target precedes every RNG draw.
		if (y < 0 || y >= 256 || !level.hasChunk(x >> 4, z >> 4) || block(x, y, z) != target) return;
		int block = switch (id) {
			case 153 -> 153; // aqz.cu quartz_ore
			case 14 -> 14;   // aqz.L gold ore
			case 97 -> 97;   // aqz.bq / aqs:3 netherrack infestation, aep:395
			default -> throw new IllegalArgumentException("Unmapped R196 Nether vein id: " + id + ":" + metadata);
		};
		float scale = 1.0F;
		while (random.nextInt(2) == 0) {
			// Keep afq:81-83's double 0.6 multiplication and final float cast.
			scale = (float) (scale * (random.nextFloat() * 0.6 + 0.7F));
		}
		scale = Math.min(scale, 4.0F);
		if (size * scale <= 3.0F && random.nextInt(2) == 0) {
			if (random.nextInt(2) != 0) return;
			scale *= 2.0F;
		}
		int blocksToGrow = (int) (size * scale);
		if (blocksToGrow < 1) return;
		if (blocksToGrow == 1) {
			if (random.nextInt(3) != 0) return;
			blocksToGrow = 3;
		} else if (blocksToGrow == 2) {
			if (random.nextInt(3) == 0) return;
			blocksToGrow = 3;
		} else if (blocksToGrow > 32) {
			blocksToGrow = 32;
		}
		growVein(random, block, metadata, blocksToGrow, x, y, z);
	}

	/** afq.growVein:34-72, with must_be_supported=false for aep's Nether calls. */
	private int growVein(Random random, int id, int metadata, int remaining, int x, int y, int z) {
		if (remaining < 1 || y < 0 || y >= 256 || !level.hasChunk(x >> 4, z >> 4) || block(x, y, z) != 87) return 0;
		set(x, y, z, id, metadata);
		int grown = 1;
		for (int attempts = 0; attempts < 16; attempts++) {
			int dx = 0, dy = 0, dz = 0;
			switch (random.nextInt(3)) {
				case 0 -> dx = random.nextInt(2) == 0 ? -1 : 1;
				case 1 -> dy = random.nextInt(2) == 0 ? -1 : 1;
				default -> dz = random.nextInt(2) == 0 ? -1 : 1;
			}
			grown += growVein(random, id, metadata, remaining - grown, x + dx, y + dy, z + dz);
			if (grown == remaining) break;
		}
		return grown;
	}
}
