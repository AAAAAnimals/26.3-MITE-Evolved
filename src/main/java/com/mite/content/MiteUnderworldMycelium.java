package com.mite.content;

import java.util.List;
import java.util.Random;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * canonical {@code BiomeGenUnderworld.placeMycelium:23-63} 的忠实移植：地下世界「菌丝 post 场」装饰。
 *
 * <p>在 {@code BiomeGenUnderworld.a:17-21} 中，{@code placeMycelium} 于 {@code super.a}（群系装饰器 {@code acu}，
 * 即矿脉等）**之前**调用；调用点 {@code ChunkProviderUnderworld.a:312-313}（16 次地牢之后）。
 *
 * <p><b>逐式保留</b>：post 场 = {@code abw.getMyceliumPostField:271-277}（{@code new ChunkPostField(1, getHashedSeed(), 24, 0.0625F)}）；
 * 逐 (x,z) 取附近 post；距离² ≤ 半径²+4；每 post 独立 {@code Random}（{@code setSeed(post.seed); nextInt();}）→
 * {@code y = nextInt(nextBoolean()?16:72)+24+underworld_y_offset}、{@code height=nextInt(5)+1}；向上扫描，
 * 「上方为空气 + 该点与下方均为实心不透明整方块」时置菌丝（{@code aqz.bD}），镜像 {@code setHadNaturallyOccurringMycelium}，
 * 再 {@code setSeed(post.seed + ls.getIntPairHash(x,z)); nextInt();} 后 {@code nextInt(16)==0} 且巨型蘑菇生成器未放置时置棕蘑菇（{@code aqz.ak}）。
 *
 * <p><b>映射</b>：{@code aqz.bD}=mycelium(110)、{@code aqz.ak}=brown_mushroom(39)、{@code aou}（巨型蘑菇块）→
 * {@code BROWN/RED_MUSHROOM_BLOCK}/{@code MUSHROOM_STEM}、{@code isAlwaysSolidOpaqueStandardFormCube} →
 * {@code state.isSolidRender() && state.isCollisionShapeFullBlock(...)}（见 {@link MiteNormalCube} 的映射约定）、
 * {@code world.c(x,y,z)}=isAir → {@code state.isAir()}、{@code abw.f(...,2)}=setBlock flag 2。
 *
 * <p><b>登记（适配）</b>：① {@code isAlwaysSolidOpaqueStandardFormCube} 的 {@code is_always_solid} 分量以现代
 * {@code isCollisionShapeFullBlock} 近似（{@code is_always_opaque_standard_form_cube}↔{@code isSolidRender}）；
 * ② {@code getMyceliumPostField} 在 R196 为**每世界一次**创建并复用（{@code abw:182/267}），端口按调用构造
 * （确定性等价：field 仅依赖 hashedSeed，逐区块 {@code setSeed} 重置）。
 */
public final class MiteUnderworldMycelium {
	private MiteUnderworldMycelium() {
	}

	/** R196 {@code abw.underworld_y_offset}（地下世界 = 120）。 */
	public static final int UNDERWORLD_Y_OFFSET = 120;

	public static void placeMycelium(WorldGenLevel level, ChunkAccess chunk, int chunkOriginX, int chunkOriginZ, long hashedSeed) {
		// canonical abw.getMyceliumPostField:271-277（type=1, radius=24, chance=0.0625F）。
		MiteChunkPostField posts = new MiteChunkPostField(
				MiteChunkPostField.TYPE_UNDERWORLD_MYCELIUM, hashedSeed, 24, 0.0625F);
		Random random = new Random();

		for (int x = chunkOriginX; x < chunkOriginX + 16; x++) {
			for (int z = chunkOriginZ; z < chunkOriginZ + 16; z++) {
				List<MiteChunkPost> nearby = posts.getNearbyPostsForBlockCoords(x, z);

				for (MiteChunkPost post : nearby) {
					// canonical：!(post.getDistanceSqFromBlockCoords(x, z) > radiusSq + 4)。
					if (post.getDistanceSqFromBlockCoords(x, z) > posts.getPostMaxRadiusOfEffectSq() + 4) {
						continue;
					}

					random.setSeed(post.getSeed());
					random.nextInt();
					int y = random.nextInt(random.nextBoolean() ? 16 : 72) + 24 + UNDERWORLD_Y_OFFSET;
					int height = random.nextInt(5) + 1;

					for (int dy = 0; dy < height; dy++) {
						if (level.getBlockState(new BlockPos(x, y + 1, z)).isAir()) {
							BlockState at = level.getBlockState(new BlockPos(x, y, z));

							if (isAlwaysSolidOpaqueStandardFormCube(level, x, y, z, at) && !isGiantMushroom(at)) {
								BlockState below = level.getBlockState(new BlockPos(x, y - 1, z));

								if (isAlwaysSolidOpaqueStandardFormCube(level, x, y - 1, z, below)
										&& level.setBlock(new BlockPos(x, y, z), Blocks.MYCELIUM.defaultBlockState(), 2)) {
									setHadNaturallyOccurringMycelium(chunk);
									random.setSeed(post.getSeed() + getIntPairHash(x, z));
									random.nextInt();

									if (random.nextInt(16) == 0 && !MiteGiantMushroom.tryPlace(level, random, x, y + 1, z)) {
										level.setBlock(new BlockPos(x, y + 1, z), Blocks.BROWN_MUSHROOM.defaultBlockState(), 2);
									}
								}
							}

							break;
						}

						y++;
					}
				}
			}
		}
	}

	/** canonical {@code ls.getIntPairHash:315-319}。 */
	private static int getIntPairHash(int a, int b) {
		int hash = 17;
		hash = hash * 31 + a;
		return hash * 31 + b;
	}

	/** canonical {@code aqz.isAlwaysSolidOpaqueStandardFormCube()}（{@code aqz:444}）。 */
	private static boolean isAlwaysSolidOpaqueStandardFormCube(WorldGenLevel level, int x, int y, int z, BlockState state) {
		if (y < level.getMinY() || y > level.getMaxY()) {
			return false;
		}

		return state.isSolidRender() && state.isCollisionShapeFullBlock(level, new BlockPos(x, y, z));
	}

	/** canonical {@code block instanceof aou}（巨型蘑菇块；{@code aqz.bs/bt} 及其 stem metadata）。 */
	private static boolean isGiantMushroom(BlockState state) {
		return state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.RED_MUSHROOM_BLOCK)
				|| state.is(Blocks.MUSHROOM_STEM);
	}

	/** canonical {@code adr.setHadNaturallyOccurringMycelium:2150-2152}（区块 NBT 持久）。 */
	private static void setHadNaturallyOccurringMycelium(ChunkAccess chunk) {
		if (chunk instanceof net.fabricmc.fabric.api.attachment.v1.AttachmentTarget target) {
			target.setAttached(MiteChunkFlags.HAD_NATURALLY_OCCURRING_MYCELIUM, Boolean.TRUE);
		}
	}
}
