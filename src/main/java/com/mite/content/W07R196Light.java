package com.mite.content;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.EmptyLevelChunk;

/**
 * abw.b/n/q and nn.d(1F) queries, preserving one-shot weather override consumption.
 * Saved SKY/BLOCK arrays are supplied by the host light engine; equivalence of that engine,
 * absent R196 storage sections and update propagation remains an explicit separate dependency.
 * Block meta/direction qualification is delegated to MiteBlockProperties' canonical table.
 */
public final class W07R196Light {
	private static final Direction[] ORDER = {Direction.UP, Direction.DOWN, Direction.SOUTH,
			Direction.NORTH, Direction.EAST, Direction.WEST};
	private static final Map<Level, State> STATES = java.util.Collections.synchronizedMap(new WeakHashMap<>());
	private static final class State {
		long skyTick = Long.MIN_VALUE;
		int skyDark, drySkyDark;
		boolean ignoreWeatherForNextSample;
	}
	private W07R196Light() { }
	private static State state(Level level) { return STATES.computeIfAbsent(level, ignored -> new State()); }

	/** abw.A/a:2158-2174,3267-3272; call at the world sky-dark update point. */
	public static void updateSkyDarken(Level level) {
		State state = state(level);
		float angle = celestialAngle(level, 1.0F);
		float dark = 1.0F - (MiteR196Math.cos(angle * (float) Math.PI * 2.0F) * 2.0F + 0.5F);
		if (dark < 0.0F) dark = 0.0F;
		if (dark > 1.0F) dark = 1.0F;
		state.drySkyDark = (int) (dark * 11.0F);
		dark = 1.0F - dark;
		dark = (float) (dark * (1.0 - level.getRainLevel(1.0F) * 5.0F / 16.0));
		dark = (float) (dark * (1.0 - level.getThunderLevel(1.0F) * 5.0F / 16.0));
		dark = 1.0F - dark;
		state.skyDark = (int) (dark * 11.0F);
		state.skyTick = level.getGameTime();
	}

	/** aei:89-102, aej:37-38, ael:19-20, Underworld:30-31. */
	public static float celestialAngle(Level level, float partialTick) {
		if (level.dimension().equals(Level.END)) return 0.0F;
		if (!level.dimension().equals(Level.OVERWORLD)) return 0.5F;
		int time = (int) (level.getOverworldClockTime() % 24000L);
		float angle = (time + partialTick) / 24000.0F - 0.25F;
		if (angle < 0.0F) angle++;
		if (angle > 1.0F) angle--;
		float original = angle;
		angle = 1.0F - (float) ((Math.cos(angle * Math.PI) + 1.0) / 2.0);
		return original + (angle - original) / 3.0F;
	}

	/** aei:43 and abw:6270-6271, inclusive -radius through radius-1. */
	public static boolean withinDomain(Level level, int x, int z) {
		int radius = level.dimension().equals(Level.NETHER) ? 65536 : 524288;
		return x >= -radius && x < radius && z >= -radius && z < radius;
	}

	/** tm:207-209 and nn:1484-1485; deliberately survives queries that never reach chunk.c. */
	public static void ignoreRainAndThunderForNextSample(Level level) {
		state(level).ignoreWeatherForNextSample = true;
	}

	public static int skyDarken(Level level) {
		State state = state(level);
		if (state.skyTick != level.getGameTime()) updateSkyDarken(level);
		return state.skyDark;
	}

	/** tm:213-217 uses save/set10/query/restore, including neighbor query order. */
	public static void setSkyDarken(Level level, int value) {
		skyDarken(level);
		state(level).skyDark = value;
	}

	/** abw.b(ach):1479-1497, without neighbor sampling or weather-flag consumption. */
	public static int storedLight(Level level, LightLayer layer, int x, int y, int z) {
		if (y < 0) y = 0;
		else if (y > 255) y = 255;
		int defaultValue = layer == LightLayer.SKY ? 15 : 0;
		if (!withinDomain(level, x, z) || !level.hasChunk(x >> 4, z >> 4)) return defaultValue;
		BlockPos pos = new BlockPos(x, y, z);
		if (level.getChunkAt(pos) instanceof EmptyLevelChunk) return 0;
		return level.getBrightness(layer, pos);
	}

	/** abw.n:1366-1367. */
	public static int combinedLight(Level level, int x, int y, int z) {
		return combinedLight(level, x, y, z, true);
	}

	/** abw.b:1370-1415. Order and first actual chunk query consume the weather flag. */
	public static int combinedLight(Level level, int x, int y, int z, boolean sampleNeighbors) {
		if (!withinDomain(level, x, z)) return 15;
		if (sampleNeighbors) {
			BlockState block = y < 0 || y >= 256 ? Blocks.AIR.defaultBlockState()
					: level.getBlockState(new BlockPos(x, y, z));
			if (MiteBlockProperties.useNeighborBrightness(block)) {
				int brightness = 0;
				for (Direction direction : ORDER) {
					if (MiteBlockProperties.useNeighborBrightness(block, direction)) {
						brightness = Math.max(brightness, combinedLight(level,
								x + direction.getStepX(), y + direction.getStepY(), z + direction.getStepZ(), false));
						if (brightness > 14) break;
					}
				}
				return brightness;
			}
		}
		if (y < 0) return 0;
		if (y >= 256) y = 255;
		State state = state(level);
		if (state.skyTick != level.getGameTime()) updateSkyDarken(level);
		int subtract = state.ignoreWeatherForNextSample ? state.drySkyDark : state.skyDark;
		int value = rawCombinedLight(level, new BlockPos(x, y, z), subtract);
		state.ignoreWeatherForNextSample = false;
		return value;
	}

	/** adr.c:1125-1146. No provider skylight outside Overworld (aei.g:44). */
	private static int rawCombinedLight(Level level, BlockPos pos, int subtract) {
		if (level.getChunkAt(pos) instanceof EmptyLevelChunk) return 0;
		int sky = level.dimension().equals(Level.OVERWORLD) ? level.getBrightness(LightLayer.SKY, pos) : 0;
		int value = sky - subtract;
		int block = level.getBrightness(LightLayer.BLOCK, pos);
		if (block > value) value = block;
		return value;
	}

	/** abw.q:1635-1636. */
	public static float brightnessAt(Level level, BlockPos pos) {
		return brightness(level, combinedLight(level, pos.getX(), pos.getY(), pos.getZ()));
	}

	/** aei.a:57-69 and aej.a:17-23; all intermediate operations remain float. */
	public static float brightness(Level level, int light) {
		boolean nether = level.dimension().equals(Level.NETHER);
		float ambient = nether ? 0.1F : 0.0F;
		float inverse = 1.0F - light / 15.0F;
		float value = (1.0F - inverse) / (inverse * 3.0F + 1.0F) * (1.0F - ambient) + ambient;
		if (!nether && light > 0 && light < 15) {
			float extra = 0.001F * (15 - light);
			if (extra > 0.0F) value = value - extra;
		}
		return value;
	}

	/**
	 * acq.G through aej/ael/WorldProviderUnderworld constant providers or Overworld column identity.
	 * NaN is an explicit port-only unknown-identity sentinel, never a canonical rainfall or a dry fallback.
	 */
	public static float canonicalRainfall(Level level, int x, int z) {
		// acq:17-19 explicitly sets Hell/Underworld G=0; Sky keeps acq:42 G=0.5F.
		// These constant providers are absent from the Overworld-only MiteBiomeCatalog.
		if (level.dimension().equals(Level.NETHER)) return 0.0F;
		if (level.dimension().equals(Level.END)) return 0.5F;
		if (level.dimension().equals(MitePortalContract.UNDERWORLD_KEY)) return 0.0F;
		if (!level.dimension().equals(Level.OVERWORLD)) return Float.NaN;
		int id = MiteAgricultureClimate.biomeId(level, new BlockPos(x, 0, z));
		MiteBiomeCatalog.Entry biome = MiteBiomeCatalog.find(id);
		return biome == null ? Float.NaN : biome.rainfall;
	}

	/** nn.d:1478-1490. Gate is abw.f:965-967 (chunk exists at column, y=0 in range), not the block domain. */
	public static float entityBrightness(Entity entity) {
		Level level = entity.level();
		int x = Mth.floor(entity.getX()), z = Mth.floor(entity.getZ());
		if (!level.hasChunk(x >> 4, z >> 4)) return 0.0F;
		int y = Mth.floor(entity.getY() + entity.getBoundingBox().getYsize() * 0.66);
		float rainfall = canonicalRainfall(level, x, z);
		if (!level.isClientSide() && rainfall == 0.0F
				&& !MiteMoon.isBloodMoon(level.getOverworldClockTime(), false)) state(level).ignoreWeatherForNextSample = true;
		return brightnessAt(level, new BlockPos(x, y, z));
	}
}
