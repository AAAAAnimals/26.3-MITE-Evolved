package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * R196 {@code aqs}（默认方块 97，类名 {@code bq}）的蠹虫宿主逻辑。
 *
 * <p>canonical 事实：
 * <ul>
 *   <li>{@code aqs.java:4,63-65} metadata 0=stone、1=cobblestone、2=stone brick、3=netherrack、4=Copperspine
 *       （4 的宿主方块**仍是石头** {@code aqz.y}）；</li>
 *   <li>{@code aqs.java:77-85} 出虫类型：3 ⇒ {@code EntityNetherspawn}、4 ⇒ {@code EntityCopperspine}，
 *       其余 ⇒ 地下世界 {@code EntityHoarySilverfish} / 主世界普通 {@code tq}；</li>
 *   <li>{@code aqs.java:87-101} 破坏时**先**做成脉转换（{@code getUpdatedSilverfishBlockMetadata}）再按新 metadata 选虫，
 *       生成于 {@code (x+0.5, y, z+0.5)}，设目标玩家、播叫、{@code refreshDespawnCounter(-9600)}；</li>
 *   <li>{@code aqs.java:103-105} 成脉条件：metadata==0 且 {@code blockTypeIsNearTo(铜矿, x,y,z, 3, 3)}；</li>
 *   <li>{@code aqs.java:130-161} 六向递归把整条矿脉的宿主方块改成新 metadata；</li>
 *   <li>{@code aqs.java:121-128} 破坏**恒不掉落**（{@code return 0}）。</li>
 * </ul>
 */
public final class MiteSilverfishHost {
	public static final int META_STONE = 0;
	public static final int META_COBBLE = 1;
	public static final int META_BRICK = 2;
	public static final int META_NETHERRACK = 3;
	public static final int META_COPPERSPINE = 4;

	private MiteSilverfishHost() {
	}

	/** 该方块是否为 R196 蠹虫宿主（含端口自建的两种）。 */
	public static boolean isHost(BlockState state) {
		return metadataOf(state) >= 0;
	}

	/** canonical {@code aqs.e(int):32-38} 的逆向：方块 → metadata。 */
	public static int metadataOf(BlockState state) {
		return metadataOf(state.getBlock());
	}

	public static int metadataOf(Block block) {
		if (block == Blocks.INFESTED_STONE) {
			return META_STONE;
		}

		if (block == Blocks.INFESTED_COBBLESTONE) {
			return META_COBBLE;
		}

		if (block == Blocks.INFESTED_STONE_BRICKS) {
			return META_BRICK;
		}

		if (block == MiteBlocks.INFESTED_NETHERRACK) {
			return META_NETHERRACK;
		}

		if (block == MiteBlocks.INFESTED_COPPERSPINE) {
			return META_COPPERSPINE;
		}

		return -1;
	}

	/** metadata → 宿主方块（{@code aqs.d_:40-60}：4 仍是石头，3 是地狱岩）。 */
	public static Block blockFor(int metadata) {
		return switch (metadata) {
			case META_COBBLE -> Blocks.INFESTED_COBBLESTONE;
			case META_BRICK -> Blocks.INFESTED_STONE_BRICKS;
			case META_NETHERRACK -> MiteBlocks.INFESTED_NETHERRACK;
			case META_COPPERSPINE -> MiteBlocks.INFESTED_COPPERSPINE;
			default -> Blocks.INFESTED_STONE;
		};
	}

	/** canonical metadata → the non-infested block left behind (aqs/tq: 1 cobble, 2 brick, 3 netherrack, 0/4 stone). */
	public static Block revertedFor(int metadata) {
		return switch (metadata) {
			case META_COBBLE -> Blocks.COBBLESTONE;
			case META_BRICK -> Blocks.STONE_BRICKS;
			case META_NETHERRACK -> Blocks.NETHERRACK;
			default -> Blocks.STONE;
		};
	}

	/** abw:444-515: center column, square spiral E/S/W/N, then final east strip. */
	public static boolean copperOreNear(Level level, BlockPos pos, int horizontalRadius, int verticalRadius) {
		Block ore = MiteBlocks.ORES.get("copper_ore");
		if (ore == null) return false;
		int x = pos.getX(), z = pos.getZ(), run = 1;
		int minY = pos.getY() - verticalRadius, maxY = pos.getY() + verticalRadius;
		if (copperInColumn(level, ore, x, z, minY, maxY)) return true;
		while (run < horizontalRadius * 2 + 1) {
			for (int i = 1; i <= run; i++) { x++; if (copperInColumn(level, ore, x, z, minY, maxY)) return true; }
			for (int i = 1; i <= run; i++) { z++; if (copperInColumn(level, ore, x, z, minY, maxY)) return true; }
			run++;
			for (int i = 1; i <= run; i++) { x--; if (copperInColumn(level, ore, x, z, minY, maxY)) return true; }
			for (int i = 1; i <= run; i++) { z--; if (copperInColumn(level, ore, x, z, minY, maxY)) return true; }
			run++;
		}
		for (int i = 1; i < run; i++) { x++; if (copperInColumn(level, ore, x, z, minY, maxY)) return true; }
		return false;
	}

	private static boolean copperInColumn(Level level, Block ore, int x, int z, int minY, int maxY) {
		for (int y = minY; y <= maxY; y++) {
			if (level.getBlockState(new BlockPos(x, y, z)).is(ore)) return true;
		}
		return false;
	}

	/** canonical {@code aqs.getUpdatedSilverfishBlockMetadata:103-105}。 */
	public static int updatedMetadata(Level level, BlockPos pos, int metadata) {
		return metadata == META_STONE && copperOreNear(level, pos, 3, 3) ? META_COPPERSPINE : metadata;
	}

	/** canonical {@code aqs.convertNeighborMetadata:130-154}（六向）。 */
	public static void convertNeighbors(Level level, BlockPos pos, int oldMetadata, int newMetadata) {
		convertVein(level, pos.offset(-1, 0, 0), oldMetadata, newMetadata, true);
		convertVein(level, pos.offset(1, 0, 0), oldMetadata, newMetadata, true);
		convertVein(level, pos.offset(0, -1, 0), oldMetadata, newMetadata, true);
		convertVein(level, pos.offset(0, 1, 0), oldMetadata, newMetadata, true);
		convertVein(level, pos.offset(0, 0, -1), oldMetadata, newMetadata, true);
		convertVein(level, pos.offset(0, 0, 1), oldMetadata, newMetadata, true);
	}

	/** canonical {@code aqs.convertVeinMetadata:156-161}。 */
	public static void convertVein(Level level, BlockPos pos, int oldMetadata, int newMetadata, boolean performCheck) {
		// aqs:130-154 / abw:965-966: neighbor recursion never requests absent chunks.
		if (performCheck && (pos.getY() < 0 || pos.getY() >= 256
				|| !level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4))) return;
		BlockState state = level.getBlockState(pos);
		if (performCheck && !(isHost(state) && metadataOf(state) == oldMetadata)) {
			return;
		}

		if (!performCheck) {
			state = level.getBlockState(pos);
			if (!isHost(state) || metadataOf(state) != oldMetadata) {
				return;
			}
		}

		level.setBlock(pos, blockFor(newMetadata).defaultBlockState(), 2);
		convertNeighbors(level, pos, oldMetadata, newMetadata);
	}

	/** canonical {@code aqs.getSilverfishTypeForMetadata:77-85}。 */
	public static EntityType<? extends Silverfish> typeFor(Level level, int metadata) {
		if (metadata == META_NETHERRACK) {
			return MiteEntities.NETHERSPAWN;
		}

		if (metadata == META_COPPERSPINE) {
			return MiteEntities.COPPERSPINE;
		}

		boolean underworld = level instanceof ServerLevel serverLevel
				&& MiteTimeForwardingRuntime.dimensionOf(serverLevel) == MiteTimeForwarding.Dimension.UNDERWORLD;
		return underworld ? MiteEntities.HOARY_SILVERFISH : EntityTypes.SILVERFISH;
	}

	/** aqs.updateTick:164-185; no random draw and no forced neighbor-chunk load. */
	public static void naturalTick(ServerLevel level, BlockPos pos, BlockState state) {
		if (level.dimension() == Level.NETHER) return;
		boolean playerNearby = false;
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) <= 16.0 * 16.0) {
				playerNearby = true;
				break;
			}
		}
		if (!playerNearby || metadataOf(state) != META_STONE) return;
		int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
			if (dx == 0 && dz == 0) continue;
			var neighbor = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
			if (neighbor == null || neighbor.isEmpty()) return;
		}
		int updated = updatedMetadata(level, pos, META_STONE);
		if (updated != META_STONE) convertVein(level, pos, META_STONE, updated, false);
	}

	/**
	 * canonical {@code aqs.spawnSilverfishEntity:87-101}：先成脉转换（含六向递归），再按最终 metadata 出虫，
	 * 落点 {@code (x+0.5, y, z+0.5)}、设目标、播叫、{@code refreshDespawnCounter(-9600)}。
	 */
	public static void spawnAfterBreak(ServerLevel level, BlockPos pos, int metadata, LivingEntity target) {
		int updated = updatedMetadata(level, pos, metadata);
		if (updated != metadata) {
			convertNeighbors(level, pos, metadata, updated);
			metadata = updated;
		}

		EntityType<? extends Silverfish> type = typeFor(level, metadata);
		Silverfish silverfish = type.create(level, EntitySpawnReason.TRIGGERED);
		if (silverfish == null) {
			return;
		}

		silverfish.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
		level.addFreshEntity(silverfish);
		silverfish.spawnAnim();
		if (target != null) {
			silverfish.setTarget(target);
		}
		silverfish.playAmbientSound();
		silverfish.setNoActionTime(-9600); // refreshDespawnCounter(-9600)
	}

	/** 便于 mixin 判定「破坏者是否为玩家」。 */
	public static LivingEntity responsible(ServerPlayer player) {
		return player;
	}
}
