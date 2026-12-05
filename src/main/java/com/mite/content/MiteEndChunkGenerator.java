package com.mite.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** aeu地形与adl/afv装饰；预设按ael.b使用固定末地群系。实体行为仍属主线09，游戏未验。 */
public final class MiteEndChunkGenerator extends ChunkGenerator {
	public static final MapCodec<MiteEndChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
			Codec.LONG.fieldOf("seed").forGetter(g -> g.seed)).apply(inst, MiteEndChunkGenerator::new));
	private final long seed;
	public MiteEndChunkGenerator(BiomeSource source, long seed) { super(source); this.seed = seed; }
	@Override protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }
	private static BlockState state(byte id) { return id == 0 ? Blocks.AIR.defaultBlockState() : Blocks.END_STONE.defaultBlockState(); }
	@Override public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
			StructureManager structures, BiomeManager biomes, WorldGenRegion region, Set<Holder<Biome>> possibleBiomes) {
		int cx = chunk.getPos().x(), cz = chunk.getPos().z();
		byte[] blocks = new MiteEndTerrain(randomState.seed()).generate(cx, cz);
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < 128; y++) {
			chunk.setBlockState(new BlockPos(cx * 16 + x, y, cz * 16 + z), state(blocks[(x * 16 + z) * 128 + y]), 0);
		}
		Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
		return CompletableFuture.completedFuture(chunk);
	}
	@Override public int getGenDepth() { return 128; }
	@Override public int getMinY() { return 0; }
	@Override public int getSeaLevel() { return 0; }
	@Override public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heights, RandomState randomState) {
		byte[] blocks = new MiteEndTerrain(randomState.seed()).generate(x >> 4, z >> 4);
		int base = ((x & 15) * 16 + (z & 15)) * 128;
		for (int y = 127; y >= 0; y--) if (type.isOpaque().test(state(blocks[base + y]))) return y + 1;
		return 0;
	}
	@Override public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heights, RandomState randomState) {
		byte[] blocks = new MiteEndTerrain(randomState.seed()).generate(x >> 4, z >> 4);
		int base = ((x & 15) * 16 + (z & 15)) * 128;
		BlockState[] column = new BlockState[128];
		for (int y = 0; y < 128; y++) column[y] = state(blocks[base + y]);
		return new NoiseColumn(0, column);
	}
	@Override public void spawnOriginalMobs(WorldGenRegion region) { }
	@Override public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		MiteEndDecoration.decorate(new MiteEndDecoration.World() {
			@Override public int block(int x, int y, int z) {
				if (y < 0 || y >= 256) return 0;
				BlockState state = level.getBlockState(new BlockPos(x, y, z));
				return state.isAir() ? 0 : state.is(Blocks.END_STONE) ? 121 : -1;
			}
			@Override public int topSolid(int x, int z) {
				for (int y = 255; y > 0; y--) if (block(x, y, z) != 0) return y + 1;
				return -1;
			}
			@Override public void set(int x, int y, int z, int id) {
				// canonical（O-026 项 4 引证）：49=aqz.au obsidian（aqz.java:89；发射点 afv.java:32）、
				// 7=aqz.E bedrock（aqz.java:34；发射点 afv.java:41）。
				BlockState state = switch (id) {
					case 49 -> Blocks.OBSIDIAN.defaultBlockState();
					case 7 -> Blocks.BEDROCK.defaultBlockState();
					default -> throw new IllegalArgumentException("Unmapped R196 End decoration block id: " + id);
				};
				level.setBlock(new BlockPos(x, y, z), state, 2);
			}
			@Override public void crystal(double x, double y, double z, float yaw) {
				// A repeated decoration pass must not duplicate the R196 crystal at
				// the same pillar top.  The random draw has already occurred in
				// afv.a:38, so this guard does not alter first-generation RNG order.
				if (!level.getLevel().getEntities(net.minecraft.world.entity.EntityTypes.END_CRYSTAL,
						new AABB(x - 0.05D, y - 0.05D, z - 0.05D, x + 0.05D, y + 0.05D, z + 0.05D),
						crystal -> true).isEmpty()) return;
				var crystal = new net.minecraft.world.entity.boss.enderdragon.EndCrystal(
						net.minecraft.world.entity.EntityTypes.END_CRYSTAL, level.getLevel());
				crystal.setPos(x, y, z); crystal.setYRot(yaw); crystal.setXRot(0.0F);
				level.addFreshEntity(crystal);
			}
			@Override public void dragon(double x, double y, double z, float yaw) {
				// R196 adl.a:18-22 creates one dragon from the (0,0) population
				// chunk.  Modern decoration may be retried, so do not duplicate the
				// player-visible boss entity; the MITE dimension disables the modern
				// EnderDragonFight and therefore has no competing automatic spawn.
				if (!level.getLevel().getDragons().isEmpty()) return;
				var dragon = new net.minecraft.world.entity.boss.enderdragon.EnderDragon(
						net.minecraft.world.entity.EntityTypes.ENDER_DRAGON, level.getLevel());
				dragon.setPos(x, y, z); dragon.setYRot(yaw); dragon.setXRot(0.0F);
				level.addFreshEntity(dragon);
			}
		}, level.getSeed(), chunk.getPos().x(), chunk.getPos().z());
	}
	@Override public void addDebugScreenInfo(List<String> lines, RandomState randomState, BlockPos pos, SamplerContext context) { }
}
