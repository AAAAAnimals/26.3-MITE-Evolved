package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.Registries;

/** 矿井放置的现代方块边界；保留 agi 的随机消费后再写入方块/实体。 */
public final class MiteStructureBlockAdapter implements MiteStructurePlacementWorld {
	private final WorldGenLevel level;
	private final int day;
	private MinecartChest pendingMinecart;
	public MiteStructureBlockAdapter(WorldGenLevel level, int canonicalDay) { this.level = level; this.day = canonicalDay; }
	@Override public int dayOfWorld() { return day; }
	@Override public int block(int x, int y, int z) {
		if (y < 0 || y >= 256) return 0;
		BlockState state = level.getBlockState(new BlockPos(x, y, z));
		if (state.isAir()) return 0;
		if (state.is(Blocks.WATER)) return 9;
		if (state.is(Blocks.LAVA)) return 11;
		if (state.is(Blocks.LILY_PAD)) return 111; // ahp:106-110 pillars continue through waterlilies
		if (state.is(Blocks.STONE)) return 1;
		if (state.is(Blocks.GRASS_BLOCK)) return 2;
		if (state.is(Blocks.DIRT)) return 3;
		if (state.is(Blocks.OAK_PLANKS)) return 5;
		if (state.is(Blocks.COBWEB)) return 30;
		if (state.is(Blocks.OAK_FENCE)) return 85;
		if (state.is(Blocks.RAIL)) return 66;
		// 当前调用只判0或>0；未知实块用明确的非canonical哨兵，不能伪装成石头。
		return Integer.MAX_VALUE;
	}
	@Override public boolean liquid(int x, int y, int z) {
		BlockState state = level.getBlockState(new BlockPos(x, y, z));
		return state.is(Blocks.WATER) || state.is(Blocks.LAVA);
	}
	private static final java.util.Set<String> MITE_UNMAPPED_SEEN = java.util.concurrent.ConcurrentHashMap.newKeySet();

	private static boolean MITE_UNMAPPED_DIAG(String key) { return MITE_UNMAPPED_SEEN.size() < 40 && MITE_UNMAPPED_SEEN.add(key); }

	@Override public void set(int x, int y, int z, int id, int metadata, int flags) {
		BlockState state = switch (id) {
			case 0 -> Blocks.AIR.defaultBlockState();
			case 3 -> Blocks.DIRT.defaultBlockState();
			case 4 -> Blocks.COBBLESTONE.defaultBlockState();
			case 8 -> Blocks.WATER.defaultBlockState();
			case 10 -> Blocks.LAVA.defaultBlockState();
			// R196 art subtypes: oak/spruce/birch/jungle (ahp uses spruce, metadata 1).
			case 5 -> switch (metadata) {
				case 0 -> Blocks.OAK_PLANKS.defaultBlockState();
				case 1 -> Blocks.SPRUCE_PLANKS.defaultBlockState();
				case 2 -> Blocks.BIRCH_PLANKS.defaultBlockState();
				case 3 -> Blocks.JUNGLE_PLANKS.defaultBlockState();
				default -> null;
			};
			case 20 -> Blocks.GLASS.defaultBlockState();
			case 43 -> doubleSlabState(metadata);
			// BlockSlabGroup1.java:26-42: subtype 1 is sandstone; bit 8 selects the upper half.
			case 44 -> ((metadata & 7) == 1 ? Blocks.SANDSTONE_SLAB : Blocks.STONE_SLAB).defaultBlockState()
					.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, (metadata & 8) != 0
							? net.minecraft.world.level.block.state.properties.SlabType.TOP
							: net.minecraft.world.level.block.state.properties.SlabType.BOTTOM);
			// aqp.java:311-328: low two bits are facing; bit 4 selects the upper half.
			// Village roofs/steps (ajc/ajd/aje/ajh/aji) use every facing, not just metadata 0.
			case 53 -> metadata >= 0 && metadata < 8 ? Blocks.OAK_STAIRS.defaultBlockState()
					.setValue(StairBlock.FACING, switch (metadata & 3) {
						case 1 -> net.minecraft.core.Direction.WEST;
						case 2 -> net.minecraft.core.Direction.SOUTH;
						case 3 -> net.minecraft.core.Direction.NORTH;
						default -> net.minecraft.core.Direction.EAST;
					})
					.setValue(StairBlock.HALF, (metadata & 4) != 0 ? Half.TOP : Half.BOTTOM) : null;
			case 59 -> Blocks.WHEAT.defaultBlockState();
			case 60 -> Blocks.FARMLAND.defaultBlockState();
			case 61 -> Blocks.FURNACE.defaultBlockState();
			case 235 -> MiteBlocks.WHEAT_DEAD.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, metadata);
			case 236 -> MiteBlocks.CARROTS_DEAD.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, metadata);
			case 237 -> MiteBlocks.POTATOES_DEAD.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, metadata);
			case 238 -> MiteBlocks.ONIONS_DEAD.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, metadata);
			case 77 -> Blocks.OAK_BUTTON.defaultBlockState() // Keep existing iron-door controls.
					.setValue(net.minecraft.world.level.block.ButtonBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL)
					.setValue(net.minecraft.world.level.block.ButtonBlock.FACING, switch (metadata & 7) {
						case 1 -> net.minecraft.core.Direction.EAST;
						case 2 -> net.minecraft.core.Direction.WEST;
						case 3 -> net.minecraft.core.Direction.SOUTH;
						default -> net.minecraft.core.Direction.NORTH;
					})
					.setValue(net.minecraft.world.level.block.ButtonBlock.POWERED, (metadata & 8) != 0);
			case 72 -> Blocks.OAK_PRESSURE_PLATE.defaultBlockState();
			case 47 -> Blocks.BOOKSHELF.defaultBlockState();
			case 58 -> BuiltInRegistries.BLOCK.getValueOrThrow(net.minecraft.resources.ResourceKey.create(Registries.BLOCK,
                    Identifier.fromNamespaceAndPath("mite", "tool_table_" + switch (metadata) {
                        case 4 -> "copper";
                        case 5 -> "silver";
                        case 6 -> "gold";
                        case 7 -> "iron";
                        case 8 -> "ancient_metal";
                        case 9 -> "mithril";
                        case 10 -> "adamantium";
                        case 11 -> "obsidian";
                        case 12 -> "obsidian_spruce";
                        case 13 -> "obsidian_birch";
                        case 14 -> "obsidian_jungle";
                        default -> "flint";
                    }))).defaultBlockState();
			case 17 -> Blocks.OAK_LOG.defaultBlockState();
			case 102 -> Blocks.GLASS_PANE.defaultBlockState();
			case 64 -> {
				int facing = metadata & 3;
				var direction = switch (facing) {
					case 1 -> net.minecraft.core.Direction.NORTH;
					case 2 -> net.minecraft.core.Direction.EAST;
					case 3 -> net.minecraft.core.Direction.SOUTH;
					default -> net.minecraft.core.Direction.WEST;
				};
				yield Blocks.OAK_DOOR.defaultBlockState()
						.setValue(net.minecraft.world.level.block.DoorBlock.FACING, direction)
						.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
								(metadata & 8) != 0 ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
			}
			case 65 -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,
				switch (metadata) { case 2 -> net.minecraft.core.Direction.NORTH; case 3 -> net.minecraft.core.Direction.SOUTH; case 4 -> net.minecraft.core.Direction.WEST; case 5 -> net.minecraft.core.Direction.EAST; default -> net.minecraft.core.Direction.NORTH; });
			// aqz:107 (aqp(67, B, 0)); aqp:24-25,311-328: cobblestone, four facings, upper bit.
			case 67 -> metadata >= 0 && metadata < 8 ? Blocks.COBBLESTONE_STAIRS.defaultBlockState()
					.setValue(StairBlock.FACING, switch (metadata & 3) {
						case 1 -> net.minecraft.core.Direction.WEST;
						case 2 -> net.minecraft.core.Direction.SOUTH;
						case 3 -> net.minecraft.core.Direction.NORTH;
						default -> net.minecraft.core.Direction.EAST;
					})
					.setValue(StairBlock.HALF, (metadata & 4) != 0 ? Half.TOP : Half.BOTTOM) : null;
			case 118 -> Blocks.CAULDRON.defaultBlockState();
			case 134 -> metadata >= 0 && metadata < 8 ? Blocks.SPRUCE_STAIRS.defaultBlockState()
					.setValue(StairBlock.FACING, switch (metadata & 3) {
						case 1 -> net.minecraft.core.Direction.WEST;
						case 2 -> net.minecraft.core.Direction.SOUTH;
						case 3 -> net.minecraft.core.Direction.NORTH;
						default -> net.minecraft.core.Direction.EAST;
					})
					.setValue(StairBlock.HALF, (metadata & 4) != 0 ? Half.TOP : Half.BOTTOM) : null;
			// ahp:80 -> aoj.p_(7):140-141 -> aqz.al (red mushroom).
			case 140 -> switch (metadata) {
				case 0 -> Blocks.FLOWER_POT.defaultBlockState();
				case 7 -> Blocks.POTTED_RED_MUSHROOM.defaultBlockState();
				default -> null;
			};
			case 30 -> Blocks.COBWEB.defaultBlockState();
			case 85 -> Blocks.OAK_FENCE.defaultBlockState();
			case 101 -> Blocks.IRON_BARS.defaultBlockState();
			case 52 -> Blocks.SPAWNER.defaultBlockState();
			case 13 -> Blocks.GRAVEL.defaultBlockState();
			// aqh.java:29-41; 26.3 BlockStateData.java:982-984 preserves legacy Smooth as CUT_SANDSTONE.
			case 24 -> switch (metadata) {
				case 0 -> Blocks.SANDSTONE.defaultBlockState();
				case 1 -> Blocks.CHISELED_SANDSTONE.defaultBlockState();
				case 2 -> Blocks.CUT_SANDSTONE.defaultBlockState();
				default -> null; // Sacred (3) has separate R196 semantics; not used by ahl.
			};
			case 50 -> switch (metadata) {
				case 1 -> Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, net.minecraft.core.Direction.EAST);
				case 2 -> Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, net.minecraft.core.Direction.WEST);
				case 3 -> Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, net.minecraft.core.Direction.SOUTH);
				case 4 -> Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, net.minecraft.core.Direction.NORTH);
				default -> Blocks.TORCH.defaultBlockState();
			};
			case 89 -> Blocks.GLOWSTONE.defaultBlockState();
			case 66 -> Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,
					metadata == 1 ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH);
			case 98 -> switch (metadata) {
				case 1 -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
				case 2 -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
				case 3 -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
				default -> Blocks.STONE_BRICKS.defaultBlockState();
			};
			case 97 -> switch (metadata) {
				case 1 -> Blocks.INFESTED_COBBLESTONE.defaultBlockState();
				case 2 -> Blocks.INFESTED_STONE_BRICKS.defaultBlockState();
				default -> Blocks.INFESTED_STONE.defaultBlockState();
			};
			case 109 -> Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,
				switch (metadata) { case 1 -> net.minecraft.core.Direction.WEST; case 2 -> net.minecraft.core.Direction.SOUTH; case 3 -> net.minecraft.core.Direction.NORTH; default -> net.minecraft.core.Direction.EAST; });
			// A01-011: canonical aic.java:76-111 与 r.java:2-4 —— metadata 0南/1西/2北/3东（原误解为 0北/1东/2南/3西，导致末地框朝向反转）
			case 120 -> Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(net.minecraft.world.level.block.EndPortalFrameBlock.FACING,
				switch (metadata & 3) { case 1 -> net.minecraft.core.Direction.WEST; case 2 -> net.minecraft.core.Direction.NORTH; case 3 -> net.minecraft.core.Direction.EAST; default -> net.minecraft.core.Direction.SOUTH; })
				.setValue(net.minecraft.world.level.block.EndPortalFrameBlock.HAS_EYE, metadata >= 4);
			case 71 -> {
				int facing = metadata & 3;
				var direction = switch (facing) {
					case 1 -> net.minecraft.core.Direction.NORTH;
					case 2 -> net.minecraft.core.Direction.EAST;
					case 3 -> net.minecraft.core.Direction.SOUTH;
					default -> net.minecraft.core.Direction.WEST;
				};
				yield Blocks.IRON_DOOR.defaultBlockState()
						.setValue(net.minecraft.world.level.block.DoorBlock.FACING, direction)
						.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
								(metadata & 8) != 0 ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
			}
			case 35 -> switch (metadata) {
				case 1 -> Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.ORANGE).defaultBlockState();
				case 11 -> Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.BLUE).defaultBlockState();
				default -> Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState();
			};
			case 46 -> Blocks.TNT.defaultBlockState();
			case 70 -> Blocks.STONE_PRESSURE_PLATE.defaultBlockState();
			case 111 -> Blocks.LILY_PAD.defaultBlockState();
			case 128 -> metadata >= 0 && metadata < 8 ? Blocks.SANDSTONE_STAIRS.defaultBlockState()
					.setValue(StairBlock.FACING, switch (metadata & 3) {
						case 1 -> net.minecraft.core.Direction.WEST;
						case 2 -> net.minecraft.core.Direction.SOUTH;
						case 3 -> net.minecraft.core.Direction.NORTH;
						default -> net.minecraft.core.Direction.EAST;
					})
					.setValue(StairBlock.HALF, (metadata & 4) != 0 ? Half.TOP : Half.BOTTOM) : null;
			// ahm.java:227-229; ast.java:16-28,289-290; anw.java:54-71.
			case 29 -> metadata >= 0 && metadata < 16 && (metadata & 7) < 6
					? Blocks.STICKY_PISTON.defaultBlockState()
							.setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, switch (metadata & 7) {
								case 0 -> net.minecraft.core.Direction.DOWN;
								case 1 -> net.minecraft.core.Direction.UP;
								case 2 -> net.minecraft.core.Direction.NORTH;
								case 3 -> net.minecraft.core.Direction.SOUTH;
								case 4 -> net.minecraft.core.Direction.WEST;
								default -> net.minecraft.core.Direction.EAST;
							})
							.setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED, (metadata & 8) != 0)
					: null;
			case 48 -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
			case 55 -> Blocks.REDSTONE_WIRE.defaultBlockState();
			// ahm.java:218-220 -> apb.d:122-139; apb.java:46-79 and BlockStateData.java:3610-3645.
			case 69 -> metadata >= 0 && metadata < 16 ? Blocks.LEVER.defaultBlockState()
					.setValue(net.minecraft.world.level.block.LeverBlock.FACE, switch (metadata & 7) {
						case 0, 7 -> net.minecraft.world.level.block.state.properties.AttachFace.CEILING;
						case 5, 6 -> net.minecraft.world.level.block.state.properties.AttachFace.FLOOR;
						default -> net.minecraft.world.level.block.state.properties.AttachFace.WALL;
					})
					.setValue(net.minecraft.world.level.block.LeverBlock.FACING, switch (metadata & 7) {
						case 1 -> net.minecraft.core.Direction.EAST;
						case 0, 2, 6 -> net.minecraft.core.Direction.WEST;
						case 3 -> net.minecraft.core.Direction.SOUTH;
						default -> net.minecraft.core.Direction.NORTH;
					})
					.setValue(net.minecraft.world.level.block.LeverBlock.POWERED, (metadata & 8) != 0) : null;
			case 93 -> Blocks.REPEATER.defaultBlockState();
			case 106 -> Blocks.VINE.defaultBlockState()
					.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, true)
					.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, true)
					.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, true)
					.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, true);
			// ahm.java:154-157,172-176; ark.java:10-17,64-73: facing, attached bit 4, powered bit 8.
			case 131 -> metadata >= 0 && metadata < 16 ? Blocks.TRIPWIRE_HOOK.defaultBlockState()
					.setValue(net.minecraft.world.level.block.TripWireHookBlock.FACING, switch (metadata & 3) {
						case 1 -> net.minecraft.core.Direction.WEST;
						case 2 -> net.minecraft.core.Direction.NORTH;
						case 3 -> net.minecraft.core.Direction.EAST;
						default -> net.minecraft.core.Direction.SOUTH;
					})
					.setValue(net.minecraft.world.level.block.TripWireHookBlock.ATTACHED, (metadata & 4) != 0)
					.setValue(net.minecraft.world.level.block.TripWireHookBlock.POWERED, (metadata & 8) != 0) : null;
			// arl.java:15-23,45-55: temple meta 4 is taut and unpowered (modern has no raised property).
			case 132 -> metadata >= 0 && metadata < 8 ? Blocks.TRIPWIRE.defaultBlockState()
					.setValue(net.minecraft.world.level.block.TripWireBlock.ATTACHED, (metadata & 4) != 0)
					.setValue(net.minecraft.world.level.block.TripWireBlock.POWERED, (metadata & 1) != 0) : null;
			default -> null;
		};
		// Unmapped id/metadata: skip the write (Random already consumed) instead of crashing generation.
		if (state == null) {
			// 2026-10-22 诊断（女巫小屋残缺）：未映射的 legacy id/metadata 会被**静默跳过**，
			// 结构就缺件。这里把前 40 个不同的 (id,meta) 打出来，一次进小屋即可列出缺口。
			if (MITE_UNMAPPED_DIAG(id + ":" + metadata)) {
				com.mite.MiteMod.LOGGER.warn("[MITE][STRUCT-DIAG] unmapped legacy id={} meta={} at {},{},{}", id, metadata, x, y, z);
			}

			return;
		}
		if (metadata != 0 && id != 50 && id != 53 && id != 64 && id != 65 && id != 67 && id != 71 && id != 98 && id != 97 && id != 109
				&& id != 5 && id != 77 && id != 134 && id != 140
				&& id != 29 && id != 69 && id != 131 && id != 132
				&& id != 120 && id != 35 && id != 128 && id != 106 && !(id >= 235 && id <= 238 && metadata >= 2 && metadata <= 6) && !(id == 13 && metadata == 1) && !(id == 24 && (metadata == 1 || metadata == 2))
				&& !(id == 66 && metadata == 1) && !(id == 89 && metadata == 15) && !(id == 43 || id == 44))
			return;
		level.setBlock(new BlockPos(x, y, z), state, flags);
	}
	@Override public void villageDoor(int x, int y, int z, int metadata) {
		// xk:38-65: compare the two side columns and adjacent doors before writing either half.
		int dx = metadata == 1 ? -1 : metadata == 3 ? 1 : 0;
		int dz = metadata == 0 ? 1 : metadata == 2 ? -1 : 0;
		int left = 0, right = 0;
		boolean leftDoor = false, rightDoor = false;
		for (int h = 0; h <= 1; h++) {
			BlockPos lp = new BlockPos(x - dx, y + h, z - dz);
			BlockPos rp = new BlockPos(x + dx, y + h, z + dz);
			var ls = level.getBlockState(lp);
			var rs = level.getBlockState(rp);
			if (MiteNormalCube.isNormalCube(ls, level, lp)) left++;
			if (MiteNormalCube.isNormalCube(rs, level, rp)) right++;
			leftDoor |= ls.is(Blocks.OAK_DOOR);
			rightDoor |= rs.is(Blocks.OAK_DOOR);
		}
		boolean hingeRight = leftDoor && !rightDoor || right > left;
		var facing = switch (metadata) {
			case 1 -> net.minecraft.core.Direction.NORTH;
			case 2 -> net.minecraft.core.Direction.EAST;
			case 3 -> net.minecraft.core.Direction.SOUTH;
			default -> net.minecraft.core.Direction.WEST;
		};
		var lower = Blocks.OAK_DOOR.defaultBlockState()
				.setValue(net.minecraft.world.level.block.DoorBlock.FACING, facing)
				.setValue(net.minecraft.world.level.block.DoorBlock.HINGE, hingeRight
						? net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT
						: net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT);
		var upper = lower.setValue(net.minecraft.world.level.block.DoorBlock.HALF, DoubleBlockHalf.UPPER);
		BlockPos pos = new BlockPos(x, y, z);
		level.setBlock(pos, lower, 2);
		level.setBlock(pos.above(), upper, 2);
		level.updateNeighborsAt(pos, Blocks.OAK_DOOR);
		level.updateNeighborsAt(pos.above(), Blocks.OAK_DOOR);
	}

	@Override public boolean opaqueCube(int x, int y, int z) {
		BlockState state = level.getBlockState(new BlockPos(x, y, z));
		// 本入口矿井支撑候选：原普通方块aqz.t=true，排除原不透明立方分类的非整块。
		return state.isSolidRender(); // 其它mod方块/metadata未逐项等价核验，保留待验。
	}
	@Override public int topSolid(int x, int z) {
		// abw.i:2428-2448: first solid non-leaf, not the first water/leaf surface.
		int start = Math.min(255, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
		for (int y = start; y > 0; y--) {
			BlockState state = level.getBlockState(new BlockPos(x, y, z));
			if (!state.isAir() && !(state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)
					&& MiteBlockSolidity.isSolid(state)) return y + 1;
		}
		return -1;
	}
	/** canonical {@code aei.i():235-237}: overworld provider ground level = 64 (4 only for flat {@code acg.c}). */
	@Override public int providerAverageGroundLevel() {
		return 64;
	}
	@Override public void caveSpiderSpawner(int x, int y, int z) {
		if (level.getBlockEntity(new BlockPos(x, y, z)) instanceof net.minecraft.world.level.block.entity.SpawnerBlockEntity spawner) {
			spawner.setEntityId(net.minecraft.world.entity.EntityTypes.CAVE_SPIDER, level.getRandom());
		}
	}
	@Override public void silverfishSpawner(int x, int y, int z) {
		if (level.getBlockEntity(new BlockPos(x, y, z)) instanceof net.minecraft.world.level.block.entity.SpawnerBlockEntity spawner) {
			spawner.setEntityId(net.minecraft.world.entity.EntityTypes.SILVERFISH, level.getRandom());
		}
	}
	@Override public void torchWithDefaultMetadata(int x, int y, int z) {
		BlockPos pos = new BlockPos(x, y, z);
		// BlockMounted:70-85: DOWN,WEST,EAST,NORTH,SOUTH,UP (torch has no UP support).
		for (net.minecraft.core.Direction support : new net.minecraft.core.Direction[] {
				net.minecraft.core.Direction.DOWN, net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.EAST,
				net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.SOUTH }) {
			BlockPos neighbor = pos.relative(support);
			if (!level.hasChunk(neighbor.getX() >> 4, neighbor.getZ() >> 4)) continue;
			BlockState neighborState = level.getBlockState(neighbor);
			if (mite$r196TorchCanMount(neighborState, support.getOpposite())) {
				BlockState torch = support == net.minecraft.core.Direction.DOWN ? Blocks.TORCH.defaultBlockState()
						: Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, support.getOpposite());
				level.setBlock(pos, torch, 2);
				return;
			}
		}
	}

	/**
	 * canonical {@code arg.java:133-163}（火把的 {@code canMountToBlock}）+ 回退
	 * {@code BlockMounted.java:20-34}。{@code face} = 支撑方块朝向被挂方块的那一面
	 * （{@code BlockMounted.java:36-42}：{@code face = direction.getOppositeFace()}）。
	 *
	 * <p>逐分支对应：
	 * <ul>
	 *   <li>{@code arg:134-141} 顶面：{@code aqz.be}(栅栏85)/{@code aqz.bG}(地狱栅栏113)/{@code aqz.cg}(石墙139)
	 *       恒可挂；否则「非 {@code aqz.P}(树叶18)、非 {@code anw}(朝向方块)、且
	 *       {@code isFaceFlatAndSolid(meta, TOP)}」才可挂；</li>
	 *   <li>{@code arg:142-153} 侧面：{@code aqz.aX}(雪层78) 且 {@code depth > 2}、单层台阶的下半、
	 *       楼梯的下半（{@code metadata & 4 == 0}）；</li>
	 *   <li>{@code arg:156-157} 羊毛（{@code aqz.ag = ann(35)}）恒可挂；</li>
	 *   <li>{@code arg:159-162} 活塞族（{@code ast}/{@code asv}/{@code asu}）需 {@code face == 活塞正面}；</li>
	 *   <li>其余走 {@link #mite$r196BlockMountedCanMount}。</li>
	 * </ul>
	 */
	private boolean mite$r196TorchCanMount(BlockState neighbor, net.minecraft.core.Direction face) {
		if (face == net.minecraft.core.Direction.UP) {
			if (neighbor.getBlock() instanceof net.minecraft.world.level.block.FenceBlock
					|| neighbor.is(Blocks.NETHER_BRICK_FENCE)
					|| neighbor.getBlock() instanceof net.minecraft.world.level.block.WallBlock) {
				return true;
			}

			if (!(neighbor.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)
					&& !(neighbor.getBlock() instanceof net.minecraft.world.level.block.DirectionalBlock)
					&& MiteR196BlockFaces.isFaceFlatAndSolid(neighbor, face)) {
				return true;
			}
		} else if (face.getAxis().isHorizontal()) {
			if (neighbor.getBlock() instanceof net.minecraft.world.level.block.SnowLayerBlock
					&& neighbor.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) > 2) {
				return true;
			}

			if (neighbor.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
					&& neighbor.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
							== net.minecraft.world.level.block.state.properties.SlabType.BOTTOM) {
				return true;
			}

			if (neighbor.getBlock() instanceof net.minecraft.world.level.block.StairBlock
					&& neighbor.getValue(net.minecraft.world.level.block.StairBlock.HALF)
							== net.minecraft.world.level.block.state.properties.Half.BOTTOM) {
				return true;
			}
		}

		if (neighbor.is(net.minecraft.tags.BlockTags.WOOL)) {
			return true;
		}

		net.minecraft.core.Direction pistonFront = mite$r196PistonFront(neighbor);
		if (pistonFront != null && pistonFront == face) {
			return true;
		}

		return mite$r196BlockMountedCanMount(neighbor, face);
	}

	/** canonical {@code BlockMounted.java:20-34} 的通用「可挂」判定。 */
	private boolean mite$r196BlockMountedCanMount(BlockState neighbor, net.minecraft.core.Direction face) {
		if (neighbor.is(Blocks.FARMLAND)) {
			return true; // BlockMounted:21-22（aqz.aF = farmland 60，任意面）
		}

		if (face == net.minecraft.core.Direction.UP && neighbor.is(Blocks.JUKEBOX)) {
			return false; // BlockMounted:23-24（aqz.bd = jukebox 84）
		}

		if (neighbor.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
				|| mite$r196NeverHidesAdjacentFaces(neighbor)
				|| neighbor.is(net.minecraft.tags.BlockTags.WOOL)) {
			return false; // BlockMounted:25-26（aoz 树叶 / neverHidesAdjacentFaces / akc.n=cloth / aqo=sponge）
		}

		net.minecraft.core.Direction pistonFront = mite$r196PistonFront(neighbor);
		if (pistonFront != null) {
			return pistonFront != face; // BlockMounted:27-28（活塞不能贴正面）
		}

		if (neighbor.getBlock() instanceof net.minecraft.world.level.block.DirectionalBlock) {
			// BlockMounted:30-32（anw.getFrontFace）：朝向方块（熔炉/发射器等）不能贴正面。
			return neighbor.getValue(net.minecraft.world.level.block.DirectionalBlock.FACING) != face;
		}

		return MiteR196BlockFaces.isFaceFlatAndSolid(neighbor, face); // BlockMounted:31
	}

	/**
	 * canonical {@code aqz.neverHidesAdjacentFaces()} 的公开入口（供其它 canonical 静态表复算复用，
	 * 例如 {@code aqz.java:440} 的 {@code is_always_opaque_standard_form_cube = is_always_standard_form_cube
	 * && !neverHidesAdjacentFaces}，消费点 {@code abr.java:267} 的 {@code aqz.t[]}）。
	 *
	 * <p>实现见 {@link #mite$r196NeverHidesAdjacentFaces(BlockState)}；抽出公开壳是为了避免第二份 97 id 集合
	 * 在两处漂移。
	 */
	public static boolean r196NeverHidesAdjacentFaces(BlockState state) {
		return MiteStructureBlockAdapter.mite$r196NeverHidesAdjacentFaces(state);
	}

	/**
	 * canonical {@code aqz.neverHidesAdjacentFaces()}（{@code aqz.java:440-452} 的常量表标志）：
	 * 凡构造器里 {@code new BlockConstants().setNeverHidesAdjacentFaces()} 的方块（标志随继承传播到子类）
	 * 都返回 true。**id 集合由脚本从 aqz.java 全表解出（97 项，逐条见回执 results-019 的
	 * {@code neverHidesIdSet}）**，本方法按现代类族映射：
	 * <pre>
	 * amv  anvilIron145 / Copper229 / Silver230 / Gold231 / Mithril232 / Adamantium233 / AncientMetal254
	 * ana  beacon138        api  mobSpawner52     aob  dragonEgg122      aod  enderChest130
	 * anb  bed26            and  brewingStand117  ank  chest54/146       aoj  flowerPot140
	 * anh  cake92           anm  cocoa127         aog  fenceGate107      aoh  fence85/113
	 * aoi  fire51           aol  glass20          apb  lever69           aqb  redstoneDust55（→ RedstoneWireBlock）
	 * aqe  reeds83          aqj  sign63/68        aqk  skull144          aqw  endPortal119（→ Blocks.END_PORTAL）
	 * aqy  fenceIron101 / thinGlass102 / (199) / fenceCopper213 / Silver214 / Gold215 / (216) / (217)
	 * arg  torch50          ari  trapdoor96       ark  tripWireSource131 arl  tripWire132
	 * arm  vine106          arn  cobbleWall139    arp  web30             anz  door64/71/208-212/253
	 * aqi  sapling6         aqv  tallgrass31      ant  deadbush32        ane  dandelion37
	 * apj  mushroom39/40    apw  pressurePlate70/72  apn notGate75/76    aqr button77 / arr button143
	 * aqq  pumpkinStem104/105   apl netherStalk115    aro waterlily111
	 * apv  goldenRail27 / activator157    anu detectorRail28    aqa rail66
	 * arq  weightedPlate147/148    ani carrots141    apt potatoes142    anr crops59
	 * apd/ape  water8/9 / lava10/11        aoy ladder65
	 * </pre>
	 * MITE 专有 id 的端口载体（R196 类 → 端口实际类；只要端口类落在上列某个 vanilla 族里就自动命中，
	 * 换父类换到族外的必须显式补 instanceof）：
	 * <pre>
	 * amv(铁砧)        → com.mite.content.MiteAnvilBlock（extends FallingBlock，族外 ⇒ 已显式补）
	 * BlockOnion234/OnionDead238/CropsDead235/CarrotDead236/PotatoDead237
	 *                  → MiteOnionBlock（extends CropBlock ✓ 命中 CropBlock 行）
	 * BlockStrongbox239-244/255 → MiteStrongboxBlock（extends ChestBlock ✓）
	 * BlockSpark246    → W02SparkBlock（extends FireBlock ✓ 命中 BaseFireBlock 行）
	 * BlockBush249     → MiteBlueberryBushBlock（extends BushBlock ✓）
	 * BlockFlowerMulti38 → MiteFlowerBlock（extends VegetationBlock ⇒ 依赖 VegetationBlock 行）
	 * BlockFlowerPotMulti248 → MitePottedWitherwoodBlock（extends FlowerPotBlock ✓）
	 * </pre>
	 * 仍未映射：{@code BlockGrowingPlant}（宿主无同方块，结构不会把火把挂上去）。
	 */
	private static boolean mite$r196NeverHidesAdjacentFaces(BlockState state) {
		net.minecraft.world.level.block.Block block = state.getBlock();
		return block instanceof net.minecraft.world.level.block.LiquidBlock                    // water8/9 lava10/11
				// 26.3 的植被族根类是 VegetationBlock（BushBlock / CropBlock / FlowerBlock / SaplingBlock /
				// TallGrassBlock / DryVegetationBlock / MushroomBlock / LilyPadBlock 都直接或间接继承它）；
				// canonical 里 sapling6/flower37-40/tallgrass31/deadbush32/mushroom39-40/crops59/waterlily111
				// 全部带 setNeverHidesAdjacentFaces，故在族根判定（比逐个 BushBlock 子类更不易漏）。
				|| block instanceof net.minecraft.world.level.block.VegetationBlock             // 植被族根（含 MiteFlowerBlock）
				|| block instanceof net.minecraft.world.level.block.BushBlock                  // 冗余保底（VegetationBlock 的子类）
				|| block instanceof net.minecraft.world.level.block.CropBlock                  // crops59/carrots141/potatoes142/onions234-238
				|| block instanceof net.minecraft.world.level.block.StemBlock                  // pumpkinStem104/105
				|| block instanceof net.minecraft.world.level.block.NetherWartBlock           // netherStalk115
				|| block instanceof net.minecraft.world.level.block.RedstoneWireBlock          // redstoneDust55（canonical aqb.java:15）
				|| block instanceof net.minecraft.world.level.block.BaseRailBlock              // rail66/golden27/detector28/activator157
				|| block instanceof net.minecraft.world.level.block.ButtonBlock                // button77/143
				|| block instanceof net.minecraft.world.level.block.PressurePlateBlock         // pressurePlate70/72
				|| block instanceof net.minecraft.world.level.block.WeightedPressurePlateBlock // weightedPlate147/148
				|| block instanceof net.minecraft.world.level.block.NoteBlock                  // notGate75/76
				|| block instanceof net.minecraft.world.level.block.DiodeBlock                 // repeater/comparator
				|| block instanceof net.minecraft.world.level.block.ChestBlock                 // chest54/146
				|| block instanceof net.minecraft.world.level.block.BedBlock                   // bed26
				|| block instanceof net.minecraft.world.level.block.DoorBlock                  // door64/71/208-212/253
				|| block instanceof net.minecraft.world.level.block.TrapDoorBlock              // trapdoor96
				|| block instanceof net.minecraft.world.level.block.FenceBlock                 // fence85/113
				|| block instanceof net.minecraft.world.level.block.FenceGateBlock             // fenceGate107
				|| block instanceof net.minecraft.world.level.block.WallBlock                  // cobbleWall139
				|| block instanceof net.minecraft.world.level.block.IronBarsBlock              // fenceIron101/thinGlass102/199/213-217 + 玻璃板
				|| block instanceof net.minecraft.world.level.block.LadderBlock                // ladder65
				|| block instanceof net.minecraft.world.level.block.LeverBlock                 // lever69
				|| block instanceof net.minecraft.world.level.block.TorchBlock                 // torch50
				|| block instanceof net.minecraft.world.level.block.WallTorchBlock             // torch50(侧面)
				|| block instanceof net.minecraft.world.level.block.RedstoneTorchBlock         // 红石火把
				|| block instanceof net.minecraft.world.level.block.BaseFireBlock              // fire51
				|| block instanceof net.minecraft.world.level.block.SugarCaneBlock             // reeds83
				|| block instanceof net.minecraft.world.level.block.VineBlock                  // vine106
				|| block instanceof net.minecraft.world.level.block.LilyPadBlock               // waterlily111
				|| block instanceof net.minecraft.world.level.block.FlowerPotBlock             // flowerPot140
				|| block instanceof net.minecraft.world.level.block.CakeBlock                  // cake92
				|| block instanceof net.minecraft.world.level.block.BrewingStandBlock           // brewingStand117
				|| block instanceof net.minecraft.world.level.block.CocoaBlock                 // cocoa127
				// 端口铁砧换了父类（MiteAnvilBlock extends FallingBlock，MiteAnvilBlock.java:51，
				// 无 noOcclusion/getShape 覆写 ⇒ 渲染为满遮挡形状），按 vanilla AnvilBlock 匹配会漏掉它；
				// canonical amv.java:11-12 调 setNeverHidesAdjacentFaces ⇒ 必须恒返回 true。
				|| block instanceof com.mite.content.MiteAnvilBlock                          // anvil145/229-233/254（端口铁砧）
				|| block instanceof net.minecraft.world.level.block.AnvilBlock                // 保底：原生铁砧实例（如结构里放 vanilla 方块）
				|| block instanceof net.minecraft.world.level.block.SkullBlock                 // skull144
				|| block instanceof net.minecraft.world.level.block.SignBlock                  // sign63/68
				|| block instanceof net.minecraft.world.level.block.TripWireBlock              // tripWire132
				|| block instanceof net.minecraft.world.level.block.TripWireHookBlock         // tripWireSource131
				|| state.is(Blocks.BEACON)                                                     // beacon138
				|| state.is(Blocks.SPAWNER)                                                    // mobSpawner52
				|| state.is(Blocks.DRAGON_EGG)                                                 // dragonEgg122
				|| state.is(Blocks.ENDER_CHEST)                                                // enderChest130
				|| state.is(Blocks.GLASS)                                                      // glass20
				|| state.is(Blocks.COBWEB)                                                     // web30
				|| state.is(Blocks.END_PORTAL)                                                 // aqw.java:7 末地传送门119（超维方块，现代无 instanceof 族）
				|| state.is(Blocks.SPONGE);                                                    // aqz.Q = aqo(19)
	}

	/** 活塞三族的「正面」：canonical {@code aqz.ae.getFrontFace(metadata)}（aqz.ae = pistonBase 33）。 */
	private static net.minecraft.core.Direction mite$r196PistonFront(BlockState state) {
		if (state.getBlock() instanceof net.minecraft.world.level.block.piston.PistonBaseBlock) {
			return state.getValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING);
		}

		if (state.getBlock() instanceof net.minecraft.world.level.block.piston.MovingPistonBlock) {
			return state.getValue(net.minecraft.world.level.block.piston.MovingPistonBlock.FACING);
		}

		if (state.getBlock() instanceof net.minecraft.world.level.block.piston.PistonHeadBlock) {
			return state.getValue(net.minecraft.world.level.block.piston.PistonHeadBlock.FACING);
		}

		return null;
	}

	@Override public boolean mineshaftChest(java.util.Random random, int x, int y, int z,
			int coordBaseMode, MiteStructureBoundingBox clip) {
		// agi:210/216 evaluates the book/table and count before entering the
		// helper. agi:153-154 rolls rail metadata only after clip/air succeeds.
		var book = MiteUnderworldLoot.rollEnchantedBook(random).book();
		int rolls = 3 + random.nextInt(4);
		if (!clip.contains(x, y, z) || !level.getBlockState(new BlockPos(x, y, z)).isAir()) return false;
		int metadata = random.nextBoolean() ? 1 : 0;
		if (coordBaseMode == 1 || coordBaseMode == 3) metadata = metadata == 1 ? 0 : 1;
		level.setBlock(new BlockPos(x, y, z), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,
				metadata == 1 ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH), 2);
		var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
				.getOptional(Identifier.withDefaultNamespace("chest_minecart"))
				.orElseThrow(() -> new IllegalStateException("Missing minecraft:chest_minecart entity type"));
		pendingMinecart = new MinecartChest((net.minecraft.world.entity.EntityType<? extends MinecartChest>) type, level.getLevel());
		pendingMinecart.setPos(x + 0.5D, y + 0.5D, z + 0.5D);
		final MinecartChest cart = pendingMinecart;
		MiteStructureChestLoot.generate(random, MiteMineshaftLoot.withBook(), new MiteStructureChestLoot.Inventory() {
			private ItemStack stack;
			@Override public int size() { return cart.getContainerSize(); }
			@Override public boolean signatureAdded(MiteStructureChestLoot.Entry entry) { return false; }
			@Override public void addSignature(MiteStructureChestLoot.Entry entry) {
				throw new IllegalStateException("No signatures in R196 mineshaft table");
			}
			@Override public void prepare(MiteStructureChestLoot.Entry entry, int count, boolean damage) {
				Item item = resolveItem(entry.canonicalItem());
				if (item == null) { stack = null; return; }
				stack = new ItemStack(item, count);
				if ("enchanted_book".equals(entry.canonicalItem()))
					MiteUnderworldItems.applyBookEnchantment(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT), stack, book);
				if (damage) MiteUnderworldItems.applyRandomItemStackDamageForChest(stack);
			}
			@Override public void write(int slot) { if (stack != null) cart.setItem(slot, stack); }
		}, rolls, true, day, y);
		return true;
	}
	@Override public void spawnChestMinecart() {
		if (pendingMinecart != null) {
			level.addFreshEntity(pendingMinecart);
			pendingMinecart = null;
		}
	}

	@Override public void villageStoreChest(java.util.Random random, int x, int y, int z, MiteStructureBoundingBox clip) {
		// aji:137-146 evaluates 3+nextInt(6) only after the clip check.
		if (!clip.contains(x, y, z)) return;
		BlockPos pos = new BlockPos(x, y, z);
		var chestBlock = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("mite", "iron_chest"));
		if (chestBlock == null) throw new IllegalStateException("Missing mite:iron_chest");
		level.setBlock(pos, chestBlock.defaultBlockState().setValue(
				net.minecraft.world.level.block.ChestBlock.FACING, net.minecraft.core.Direction.SOUTH), 2);
		int rolls = 3 + random.nextInt(6);
		if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
			MiteStructureChestLoot.generate(random, MiteVillageStore.CONTENTS, new MiteStructureChestLoot.Inventory() {
				private ItemStack stack;
				@Override public int size() { return chest.getContainerSize(); }
				@Override public boolean signatureAdded(MiteStructureChestLoot.Entry entry) { return false; }
				@Override public void addSignature(MiteStructureChestLoot.Entry entry) {
					throw new IllegalStateException("No signatures in R196 store table");
				}
				@Override public void prepare(MiteStructureChestLoot.Entry entry, int count, boolean damage) {
					Item item = resolveItem(entry.canonicalItem());
					if (item == null) { stack = null; return; }
					stack = new ItemStack(item, count);
					if (damage) MiteUnderworldItems.applyRandomItemStackDamageForChest(stack);
				}
				@Override public void write(int slot) { if (stack != null) chest.setItem(slot, stack); }
			}, rolls, true, day, y);
		}
	}

	@Override public void strongholdChest(java.util.Random random, int x, int y, int z, MiteStructureBoundingBox clip) {
		strongholdChest(random, x, y, z, clip, MiteStrongholdLoot.CONTENTS, 1, 4, net.minecraft.core.Direction.SOUTH);
	}

	@Override public void strongholdCorridorChest(java.util.Random random, int x, int y, int z, MiteStructureBoundingBox clip) {
		// ahw:106-126: WEST facing, 2 + nextInt(2) rolls, ahw table + yc.bY.b(random).
		strongholdChest(random, x, y, z, clip, MiteStrongholdLoot.CORRIDOR, 2, 2, net.minecraft.core.Direction.WEST);
	}

	@Override public void strongholdLibraryChest(java.util.Random random, int x, int y, int z, MiteStructureBoundingBox clip,
			boolean west, float[] artifactChances) {
		// aia:133-162: book roll yc.bY.a(random,1,5,2) first, then 1 + nextInt(4) rolls,
		// library table + appended book. A01-015: artifactChances 是 aia:133 的共享数组本体，
		// 首箱成功取神器会把其清零（mk:56-59），同一次 place 的第二箱因此不再命中；不得在此复制/重建。
		MiteUnderworldLoot.BookRoll book = MiteUnderworldLoot.rollEnchantedBook(random).book();
		int rolls = 1 + random.nextInt(4);
		if (!clip.contains(x, y, z)) return;
		BlockPos pos = new BlockPos(x, y, z);
		if (level.getBlockState(pos).is(Blocks.CHEST)) return;
		level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(
				net.minecraft.world.level.block.ChestBlock.FACING,
				west ? net.minecraft.core.Direction.WEST : net.minecraft.core.Direction.NORTH), 2);
		if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
			fillTempleChest(random, MiteStrongholdLoot.LIBRARY, chest, rolls, y, artifactChances, book);
		}
	}

	private void strongholdChest(java.util.Random random, int x, int y, int z, MiteStructureBoundingBox clip,
			java.util.List<MiteStructureChestLoot.Entry> table, int rollsBase, int rollsBound, net.minecraft.core.Direction facing) {
		// aif:138-150 / ahw:106-126: yc.bY.b(random) is evaluated before the rolls (Java argument order).
		var book = MiteUnderworldLoot.rollEnchantedBook(random).book();
		int rolls = rollsBase + random.nextInt(rollsBound);
		if (!clip.contains(x, y, z)) return;
		BlockPos pos = new BlockPos(x, y, z);
		// canonical ait:650：world.getBlockId(x,y,z) != chest_block_id 时才放置并抽内容；
		// 已是同类宝箱 ⇒ return false（不重填、不覆盖）。
		if (level.getBlockState(pos).is(Blocks.CHEST)) return;
		level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(
				net.minecraft.world.level.block.ChestBlock.FACING, facing), 2);
		if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
			MiteStructureChestLoot.generate(random, table, new MiteStructureChestLoot.Inventory() {
				private ItemStack stack;
				@Override public int size() { return chest.getContainerSize(); }
				@Override public boolean signatureAdded(MiteStructureChestLoot.Entry entry) { return false; }
				@Override public void addSignature(MiteStructureChestLoot.Entry entry) {
					throw new IllegalStateException("No signatures in R196 stronghold table");
				}
				@Override public void prepare(MiteStructureChestLoot.Entry entry, int count, boolean damage) {
					Item item = resolveItem(entry.canonicalItem());
					if (item == null) { stack = null; return; }
					stack = new ItemStack(item, count);
					if ("enchanted_book".equals(entry.canonicalItem())) {
						MiteUnderworldItems.applyBookEnchantment(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT), stack, book);
					}
					if (damage) MiteUnderworldItems.applyRandomItemStackDamageForChest(stack);
				}
				@Override public void write(int slot) { if (stack != null) chest.setItem(slot, stack); }
			}, rolls, true, day, y);
		}
	}

	private static Item resolveItem(String key) {
		if (key.indexOf(':') >= 0) return BuiltInRegistries.ITEM.getOptional(Identifier.parse(key)).orElse(null);
		Identifier id = Identifier.withDefaultNamespace(key);
		// Unresolved -> null: skip the slot (Random already consumed) instead of crashing generation.
		// The unresolved loot names are registered as gaps in CONTINUATION-GATE / NEXT-overworld-dungeon.md.
		return BuiltInRegistries.ITEM.getOptional(id)
				.or(() -> BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mite", key)))
				.orElse(null);
	}

	private void fillTempleChest(java.util.Random random, java.util.List<MiteStructureChestLoot.Entry> table,
			net.minecraft.world.level.block.entity.ChestBlockEntity chest, int rolls, int y, float[] artifactChances,
			MiteUnderworldLoot.BookRoll book) {
		MiteStructureChestLoot.generateWithArtifact(random, table, new MiteStructureChestLoot.Inventory() {
			private ItemStack stack;
			@Override public int size() { return chest.getContainerSize(); }
			@Override public boolean signatureAdded(MiteStructureChestLoot.Entry entry) { return false; }
			@Override public void addSignature(MiteStructureChestLoot.Entry entry) {
				throw new IllegalStateException("No signatures in R196 temple table");
			}
			@Override public void prepare(MiteStructureChestLoot.Entry entry, int count, boolean damage) {
				Item item = resolveItem(entry.canonicalItem());
				if (item == null) { stack = null; return; }
				stack = new ItemStack(item, count);
				if ("enchanted_book".equals(entry.canonicalItem())) {
					MiteUnderworldItems.applyBookEnchantment(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT), stack, book);
				}
				if (damage) MiteUnderworldItems.applyRandomItemStackDamageForChest(stack);
			}
			@Override public void write(int slot) { if (stack != null) chest.setItem(slot, stack); }
			@Override public void addArtifact(ItemStack artifact, int slot) { chest.setItem(slot, artifact); }
		}, rolls, true, day, y, artifactChances, new MiteStructureChestLoot.ArtifactContext() {
			private MiteSignatureData signatures() {
				return level.getLevel().getServer().overworld().getDataStorage().computeIfAbsent(MiteSignatureData.TYPE);
			}
			@Override public boolean bookcaseUnlocked() {
				return MiteWorldAchievements.of(level.getLevel())
						.hasAchievementUnlocked(MiteAchievement.byStatId(MiteAchievement.STAT_ID_BASE + 26)); // kp.F bookcase
			}
			@Override public boolean signatureAdded(int signature) { return signatures().added(signature); }
			@Override public void addSignature(int signature) { signatures().add(signature); }
			@Override public int dayOfWorld() { return MiteWorldAchievements.dayOfWorld(level.getLevel()); }
		});
	}

	@Override public boolean templeChest(java.util.Random random, int x, int y, int z, int facingMetadata,
			MiteUnderworldLoot.BookRoll book, java.util.List<MiteStructureChestLoot.Entry> baseTable,
			int rolls, float[] artifactChances, MiteStructureBoundingBox clip) {
		// ahl:239 / ahm:189-201,231-245: coords/clip are checked after the call-site book+rolls draws.
		if (!clip.contains(x, y, z)) return false;
		BlockPos pos = new BlockPos(x, y, z);
		if (level.getBlockState(pos).is(Blocks.CHEST)) return false;
		level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(
				net.minecraft.world.level.block.ChestBlock.FACING, chestDirection(facingMetadata)), 2);
		if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
			fillTempleChest(random, baseTable, chest, rolls, y, artifactChances, book);
		}
		return true;
	}

	@Override public boolean templeDispenser(java.util.Random random, int x, int y, int z, int metadata,
			java.util.List<MiteStructureChestLoot.Entry> table, int count, MiteStructureBoundingBox clip) {
		if (!clip.contains(x, y, z)) return false;
		BlockPos pos = new BlockPos(x, y, z);
		if (level.getBlockState(pos).is(Blocks.DISPENSER)) return false;
		level.setBlock(pos, Blocks.DISPENSER.defaultBlockState().setValue(
				net.minecraft.world.level.block.DispenserBlock.FACING, dispenserDirection(metadata)), 2);
		if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.DispenserBlockEntity dispenser) {
			int total = 0;
			for (MiteStructureChestLoot.Entry entry : table) total += entry.weight();
			for (int i = 0; i < count; i++) {
				int weight = random.nextInt(total);
				MiteStructureChestLoot.Entry chosen = null;
				for (MiteStructureChestLoot.Entry entry : table) {
					weight -= entry.weight();
					if (weight < 0) { chosen = entry; break; }
				}
				if (chosen == null) continue;
				int qty = chosen.min() + random.nextInt(chosen.max() - chosen.min() + 1);
				Item item = resolveItem(chosen.canonicalItem());
				if (chosen.maxStack() >= qty) {
					dispenser.setItem(random.nextInt(dispenser.getContainerSize()), new ItemStack(item, qty));
				} else {
					for (int k = 0; k < qty; k++) {
						dispenser.setItem(random.nextInt(dispenser.getContainerSize()), new ItemStack(item, 1));
					}
				}
			}
		}
		return true;
	}

	/** R196 ank chest metadata: 2=N,3=S,4=W,5=E. */
	private static net.minecraft.core.Direction chestDirection(int metadata) {
		return switch (metadata) {
			case 2 -> net.minecraft.core.Direction.NORTH;
			case 3 -> net.minecraft.core.Direction.SOUTH;
			case 4 -> net.minecraft.core.Direction.WEST;
			case 5 -> net.minecraft.core.Direction.EAST;
			default -> net.minecraft.core.Direction.SOUTH;
		};
	}

	/** R196 any dispenser metadata: 0=DOWN,1=UP,2=N,3=S,4=W,5=E. */
	private static net.minecraft.core.Direction dispenserDirection(int metadata) {
		return switch (metadata) {
			case 0 -> net.minecraft.core.Direction.DOWN;
			case 1 -> net.minecraft.core.Direction.UP;
			case 2 -> net.minecraft.core.Direction.NORTH;
			case 3 -> net.minecraft.core.Direction.SOUTH;
			case 4 -> net.minecraft.core.Direction.WEST;
			case 5 -> net.minecraft.core.Direction.EAST;
			default -> net.minecraft.core.Direction.NORTH;
		};
	}

	/**
	 * canonical {@code ait:640-661}：{@code clip.contains} 且**目标位置不是同类宝箱**时才放置并抽内容，
	 * 朝向用 {@code getDefaultMetadataAdjustedForCoordBaseMode(局部 SOUTH, coordBaseMode)} 旋转
	 * （{@code ank:62-65} 把 metadata 3=SOUTH 按模式转成 NORTH/EAST/SOUTH/WEST）；
	 * 已是宝箱 ⇒ 直接 return false（不重填、不消耗随机流）。
	 */
	@Override public boolean witchHutChest(java.util.Random random, int x, int y, int z, int rolls,
			MiteStructureBoundingBox clip, int coordBaseMode) {
		if (!clip.contains(x, y, z)) return false;
		BlockPos pos = new BlockPos(x, y, z);
		if (level.getBlockState(pos).is(Blocks.CHEST)) return false;
		net.minecraft.core.Direction facing = switch (coordBaseMode) {
			case 0 -> net.minecraft.core.Direction.NORTH;
			case 1 -> net.minecraft.core.Direction.EAST;
			case 2 -> net.minecraft.core.Direction.SOUTH;
			default -> net.minecraft.core.Direction.WEST;
		};
		level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(
				net.minecraft.world.level.block.ChestBlock.FACING, facing), 2);
		return mite$fillWitchHutChest(random, pos, rolls, x, y, z);
	}

	@Override public boolean witchHutChest(java.util.Random random, int x, int y, int z, int rolls, MiteStructureBoundingBox clip) {
		return witchHutChest(random, x, y, z, rolls, clip, 2);
	}

	private boolean mite$fillWitchHutChest(java.util.Random random, BlockPos pos, int rolls, int x, int y, int z) {
		if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
			MiteStructureChestLoot.generate(random, MiteWitchHutLoot.CONTENTS, new MiteStructureChestLoot.Inventory() {
				private ItemStack stack;
				@Override public int size() { return chest.getContainerSize(); }
				@Override public boolean signatureAdded(MiteStructureChestLoot.Entry entry) { return false; }
				@Override public void addSignature(MiteStructureChestLoot.Entry entry) {
					throw new IllegalStateException("No signatures in R196 witch-hut table");
				}
				@Override public void prepare(MiteStructureChestLoot.Entry entry, int count, boolean damage) {
					if ("potion".equals(entry.canonicalItem())) {
						// R196 ni:48-53 potion subtypes: build the faithful R196 effect set (no modern preset substitution).
						stack = MitePotions.createStack(entry.metadata());
						stack.setCount(count);
					} else {
						Item item = resolveItem(entry.canonicalItem());
						if (item == null) { stack = null; return; }
						stack = new ItemStack(item, count);
					}
					if (damage) MiteUnderworldItems.applyRandomItemStackDamageForChest(stack);
				}
				@Override public void write(int slot) { if (stack != null) chest.setItem(slot, stack); }
			}, rolls, true, day, y);
		}
		return true;
	}

	@Override public void witch(double x, double y, double z) {
		// canonical ahp:104-115: spawn the hut witch at (x+0.5,y,z+0.5), yaw/pitch 0, no attack target,
		// then `var11.a((oi)null)` (= finalizeSpawn) **before** `world.d(var11)`（2026-10-16 roll14b 补：
		// 现代 `EntityType.create(level, reason)` 2 参**不**触发 finalizeSpawn ⇒ 必须与骨王/女巫狼同法显式补调）。
		var witch = net.minecraft.world.entity.EntityTypes.WITCH.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (witch == null) return;
		witch.setPos(x, y, z);
		witch.setYRot(0.0F);
		witch.setXRot(0.0F);
		witch.setTarget(null);
		// SF-0021（2026-10-25 修）：canonical `ahp:110-113` 的 `tv` 由 **World** 构造、finalizeSpawn 用
		// `par1World.s`（世界随机源，`oi` 内的属性附加/左手判定都吃它）；端口原先传 WorldGenLevel
		// ⇒ 落到 population 区域随机流，既改了世界生成随机序列，也让属性收益与 R196 不同。
		// 现代 ServerLevel（= level.getLevel()）自带世界随机源，与 R196 `world.s` 同源。
		witch.finalizeSpawn(level.getLevel(), level.getLevel().getCurrentDifficultyAt(witch.blockPosition()),
				EntitySpawnReason.STRUCTURE, null);
		level.addFreshEntity(witch);
		// SF-0020（2026-10-25 修）：R196 `abw:1956-1958` 在 `spawnEntityInWorld` 成功时把
		// `spawn_x/y/z` 置为该实体脚底方块坐标；端口 `WorldGenRegion.addFreshEntity`
		// （`WorldGenRegion.java:370-374`）只把实体塞进 proto chunk，**不经过** ServerLevel 的钩子
		// ⇒ 出生点保持 0,0,0 并被写进存档（AIWanderBackToSpawn/WitchRoaming 会朝 (0,0,0) 走）。
		// 这里按 canonical 的同一语义显式置点。
		if (witch instanceof com.mite.content.MiteSpawnPoint spawn) {
			spawn.mite$setSpawnPoint(net.minecraft.util.Mth.floor(witch.getX()),
					net.minecraft.util.Mth.floor(witch.getY()), net.minecraft.util.Mth.floor(witch.getZ()));
		}
	}

	/**
	 * R196 双台阶（{@code aqz.ao} = {@code BlockDoubleSlab(43)}，{@code BlockSlabGroup1} 子类型
	 * {@code {"stone","sand","wood","cobble","brick","smoothStoneBrick","netherBrick","quartz"}}，
	 * 模型方块 {@code getModelBlock = {y(1), V(24), C(5), B(4), aq(45), br(98), bF(112), cw(155)}}；
	 * 子类型 2(wood) 在 {@code isValidMetadata} 里被排除）。端口按子类型换成整块，
	 * 避免把半砖放到本该是整块的位置（平台空洞）。
	 */
	private static net.minecraft.world.level.block.state.BlockState doubleSlabState(int metadata) {
		return switch (metadata & 7) {
			case 1 -> Blocks.SANDSTONE.defaultBlockState();
			case 3 -> Blocks.COBBLESTONE.defaultBlockState();
			case 4 -> Blocks.BRICKS.defaultBlockState();
			case 5 -> Blocks.STONE_BRICKS.defaultBlockState();
			case 6 -> Blocks.NETHER_BRICKS.defaultBlockState();
			case 7 -> Blocks.QUARTZ_BLOCK.defaultBlockState();
			default -> Blocks.STONE.defaultBlockState();
		};
	}
}
