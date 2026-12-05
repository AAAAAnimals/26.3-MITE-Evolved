package com.mite.content;

import java.util.Random;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * R196 {@code aps} portal metadata and destination contract.
 *
 * <p>The custom portal block and ordinary entity-transfer hook now carry this
 * contract into the modern runtime. Rune-gate player signalling and arrival
 * state remain a separate incomplete chain. R196 stores the destination in
 * metadata, whereas the modern Nether portal stores no equivalent -2
 * destination.</p>
 */
public final class MitePortalContract {
	public static final int OVERWORLD = 0;
	public static final int UNDERWORLD = -2;
	public static final int NETHER = -1;
	public static final int RUNEGATE_BIT = 8;
	/** R196 nn.ac:2132-2134; saved as PortalCooldown by nn.e/f. */
	public static final int PORTAL_COOLDOWN = 900;
	public static final ResourceKey<Level> UNDERWORLD_KEY = ResourceKey.create(
			ResourceKey.createRegistryKey(Identifier.parse("minecraft:dimension")),
			Identifier.fromNamespaceAndPath("mite", "underworld"));

	private MitePortalContract() {
	}

	/** R196 avj.renderRunegateEffect:918-940: dimension tint with a 20-tick fade, held opaque at 20..30. */
	public static int runegateEffectColor(int dimensionId, int counter) {
		if (counter <= 0) return 0;
		int rgb = switch (dimensionId) {
			case OVERWORLD -> 0x359FFF;
			case UNDERWORLD -> 0x4401B4;
			case NETHER -> 0xE47B4E;
			default -> 0xFFFFFF;
		};
		int alpha = (int) (Math.min(counter / 20.0F, 1.0F) * 255.0F);
		return alpha << 24 | rgb;
	}

	public static int portalCooldown(net.minecraft.world.entity.Entity entity) {
		return entity instanceof net.minecraft.world.entity.player.Player ? 10 : PORTAL_COOLDOWN;
	}


	public static int destinationBitForDimension(int dimensionId) {
		return switch (dimensionId) {
			case OVERWORLD -> 0;
			case UNDERWORLD -> 1;
			case NETHER -> 2;
			default -> throw new IllegalArgumentException(
					"R196 portal destination dimension is not handled: " + dimensionId);
		};
	}

	/** canonical {@code aps.getDestinationDimensionIdForMetadata:418-433}. */
	public static int dimensionForMetadata(int metadata) {
		if (metadata < 0 || metadata > 10 || (metadata >= 3 && metadata < 8)) {
			throw new IllegalArgumentException("Invalid R196 portal metadata: " + metadata);
		}
		return switch (metadata & ~RUNEGATE_BIT) {
			case 0 -> OVERWORLD;
			case 1 -> UNDERWORLD;
			case 2 -> NETHER;
			default -> throw new IllegalArgumentException("Invalid R196 portal destination metadata: " + metadata);
		};
	}

	/** Canonical aps dimension ids mapped to the registered modern level keys. */
	public static ResourceKey<Level> levelKeyForDimension(int dimensionId) {
		return switch (dimensionId) {
			case OVERWORLD -> Level.OVERWORLD;
			case UNDERWORLD -> UNDERWORLD_KEY;
			case NETHER -> Level.NETHER;
			default -> throw new IllegalArgumentException("Unsupported R196 dimension: " + dimensionId);
		};
	}

	/** R196 hn.a:405-413 coordinate scaling; underworld keeps coordinates unchanged. */
	public static double[] scaleCoordinates(int fromDimension, int toDimension, double x, double z) {
		if (fromDimension != toDimension) {
			if (fromDimension == NETHER) { x *= 8.0; z *= 8.0; }
			else if (toDimension == NETHER) { x /= 8.0; z /= 8.0; }
		}
		return new double[] { clampCoordinate(x), clampCoordinate(z) };
	}

	/** R196 hn.a:450-451 integer clamp bounds, preserving the original limit. */
	public static double clampCoordinate(double value) {
		return Math.max(-29999872.0, Math.min(29999872.0, (int) value));
	}

	/** canonical {@code aps.isValidMetadata:22-24}. */
	public static boolean isValidMetadata(int metadata) {
		return metadata >= 0 && metadata < 3 || metadata >= 8 && metadata < 11;
	}

	/** canonical {@code aps.isGoodSpotForPlayerToAppearAt:440-446}. */
	public static boolean isGoodArrival(boolean airAtFeet, boolean airAtHead,
			boolean solidBelow, boolean lavaBelow, boolean ceilingBedrockBelow) {
		return airAtFeet && airAtHead && solidBelow && !lavaBelow && !ceilingBedrockBelow;
	}

	/** Minimal world boundary for the canonical aps arrival scan. */
	public interface ArrivalWorld {
		boolean airOrPassable(int x, int y, int z, boolean allowLiquid);
		boolean lava(int x, int y, int z);
		boolean ceilingBedrock(int x, int y, int z);
		void ensureChunk(int chunkX, int chunkZ);
		void makeSafe(int x, int y, int z);
	}

	/**
	 * aps frame scanning boundary. In R196 the scanned block is {@code this.cF}, the portal block itself,
	 * and {@code metadata} is {@code world.h(...)} (the runestone glyph carried as metadata).
	 */
	public interface FrameWorld {
		boolean portal(int x, int y, int z);
		int metadata(int x, int y, int z);
		Block block(int x, int y, int z);
	}

	/** aps.getRunegateDestinationCoords boundary: {@code world.getRunegateDomainRadius} + {@code world.a(x,z)} biome. */
	public interface RunegateWorld extends FrameWorld {
		/** canonical abw.getRunegateDomainRadius:6266-6268 (adamantium 40000/32768, mithril /8). */
		int domainRadius(boolean adamantium);
		/** canonical acq.b Ocean biome id, compared against {@code world.a(x, z)}. */
		int biomeId(int x, int z);
	}

	/** canonical {@code aps.getFrameMinX:213-222}. */
	public static int frameMinX(FrameWorld world, int x, int y, int z) {
		boolean aligned = world.portal(x + 1, y, z);
		int minX;
		for (minX = x; world.portal(minX - 1, y, z); aligned = true) minX--;
		return aligned ? minX - 1 : minX;
	}

	/** canonical {@code aps.getFrameMaxX:224-233}. */
	public static int frameMaxX(FrameWorld world, int x, int y, int z) {
		boolean aligned = world.portal(x - 1, y, z);
		int maxX;
		for (maxX = x; world.portal(maxX + 1, y, z); aligned = true) maxX++;
		return aligned ? maxX + 1 : maxX;
	}

	/** canonical {@code aps.getFrameMinY:235-243} (always the row below the lowest portal cell). */
	public static int frameMinY(FrameWorld world, int x, int y, int z) {
		int minY = y;
		while (world.portal(x, minY - 1, z)) minY--;
		return minY - 1;
	}

	/** canonical {@code aps.getFrameMaxY:245-253}. */
	public static int frameMaxY(FrameWorld world, int x, int y, int z) {
		int maxY = y;
		while (world.portal(x, maxY + 1, z)) maxY++;
		return maxY + 1;
	}

	/** canonical {@code aps.getFrameMinZ:255-264}. */
	public static int frameMinZ(FrameWorld world, int x, int y, int z) {
		boolean aligned = world.portal(x, y, z + 1);
		int minZ;
		for (minZ = z; world.portal(x, y, minZ - 1); aligned = true) minZ--;
		return aligned ? minZ - 1 : minZ;
	}

	/** canonical {@code aps.getFrameMaxZ:266-275}. */
	public static int frameMaxZ(FrameWorld world, int x, int y, int z) {
		boolean aligned = world.portal(x, y, z - 1);
		int maxZ;
		for (maxZ = z; world.portal(x, y, maxZ + 1); aligned = true) maxZ++;
		return aligned ? maxZ + 1 : maxZ;
	}

	/**
	 * canonical {@code aps.getRunegateType:305-339}: a rune-gate is a portal whose four frame corners are all
	 * {@code runestoneMithril} or all {@code runestoneAdamantium}. Returns the matched runestone block or null.
	 */
	public static Block runegateType(FrameWorld world, int x, int y, int z) {
		int minX = frameMinX(world, x, y, z);
		int maxX = frameMaxX(world, x, y, z);
		int minY = frameMinY(world, x, y, z);
		int maxY = frameMaxY(world, x, y, z);
		int minZ = frameMinZ(world, x, y, z);
		int maxZ = frameMaxZ(world, x, y, z);
		if (maxX - minX > maxZ - minZ) {
			if (corner(world, minX, minY, z, false) && corner(world, maxX, minY, z, false)
					&& corner(world, minX, maxY, z, false) && corner(world, maxX, maxY, z, false))
				return MiteBlocks.RUNESTONE_MITHRIL;
			if (corner(world, minX, minY, z, true) && corner(world, maxX, minY, z, true)
					&& corner(world, minX, maxY, z, true) && corner(world, maxX, maxY, z, true))
				return MiteBlocks.RUNESTONE_ADAMANTIUM;
			return null;
		}
		if (corner(world, x, minY, minZ, false) && corner(world, x, minY, maxZ, false)
				&& corner(world, x, maxY, minZ, false) && corner(world, x, maxY, maxZ, false))
			return MiteBlocks.RUNESTONE_MITHRIL;
		if (corner(world, x, minY, minZ, true) && corner(world, x, minY, maxZ, true)
				&& corner(world, x, maxY, minZ, true) && corner(world, x, maxY, maxZ, true))
			return MiteBlocks.RUNESTONE_ADAMANTIUM;
		return null;
	}

	/** canonical {@code aps.isRunegate(world,x,y,z,true)}: the intensive frame-corner check. */
	public static boolean isRunegate(FrameWorld world, int x, int y, int z) {
		return runegateType(world, x, y, z) != null;
	}

	private static boolean corner(FrameWorld world, int x, int y, int z, boolean adamantium) {
		return world.block(x, y, z) == (adamantium ? MiteBlocks.RUNESTONE_ADAMANTIUM : MiteBlocks.RUNESTONE_MITHRIL);
	}

	/** canonical {@code aps.getRunegateSeed:345-361}: the four corner runestone glyph metadata packed into an int. */
	public static int runegateSeed(FrameWorld world, int x, int y, int z) {
		int minX = frameMinX(world, x, y, z);
		int maxX = frameMaxX(world, x, y, z);
		int minY = frameMinY(world, x, y, z);
		int maxY = frameMaxY(world, x, y, z);
		int minZ = frameMinZ(world, x, y, z);
		int maxZ = frameMaxZ(world, x, y, z);
		return maxX - minX > maxZ - minZ
				? world.metadata(minX, minY, z) + (world.metadata(maxX, minY, z) << 4)
						+ (world.metadata(minX, maxY, z) << 8) + (world.metadata(maxX, maxY, z) << 12)
				: world.metadata(x, minY, minZ) + (world.metadata(x, minY, maxZ) << 4)
						+ (world.metadata(x, maxY, minZ) << 8) + (world.metadata(x, maxY, maxZ) << 12);
	}

	/** canonical {@code acq.b}: the Ocean biome id compared by the rune-gate destination scan. */
	public static final int OCEAN_BIOME = 0;

	/**
	 * canonical {@code aei:43} block domain radius ({@code 524288 / (nether ? 8 : 1)}) and
	 * {@code abw:162-163} runegate radii ({@code adamantium = min(radius/2, 40000); mithril = /8}).
	 * A rune-gate's destination is drawn from this radius, in the **same** dimension.
	 */
	public static int runegateDomainRadius(int dimensionId, boolean adamantium) {
		int blockDomainRadius = dimensionId == NETHER ? 524288 / 8 : 524288;
		int adamantiumRadius = Math.min(blockDomainRadius / 2, 40000);
		return adamantium ? adamantiumRadius : adamantiumRadius / 8;
	}

	/**
	 * canonical {@code aps.getRunegateDestinationCoords:448-472}: the seed-driven destination x/z only. The caller
	 * then runs {@link #findRunegateArrival}. Adamantium rune-gates stay outside {@code radius/2} of the origin;
	 * each of the four attempts is discarded when the target column is Ocean.
	 */
	public static int[] runegateDestinationXZ(RunegateWorld world, int x, int y, int z) {
		int seed = runegateSeed(world, x, y, z);
		Block type = runegateType(world, x, y, z);
		if (seed == 0) {
			return new int[] { 0, 0 };
		}
		boolean adamantium = type == MiteBlocks.RUNESTONE_ADAMANTIUM;
		Random random = new Random(seed);
		for (int attempts = 0; attempts < 4; attempts++) {
			int radius = world.domainRadius(adamantium);
			x = random.nextInt(radius * 2) - radius;
			// canonical aps.java:461-466 `js.getDistanceFromDeltas(x, z) < runegate_domain_radius / 2`：
			// `abw.getDistanceFromDeltas(double,double):436-438` → `ls.a(double)` = `(float)Math.sqrt(...)`（**float**），
			// 右侧 `radius / 2` 为 int（整除法）⇒ Java 按 float 比较。此处逐字保留 float 收窄，
			// 否则在 sqrt 结果贴近阈值时（float ulp ≈ 6e-5 @ 半径 ~500）可能与 R196 差 1 次采样。
			for (z = random.nextInt(radius * 2) - radius;
					adamantium && (float) Math.sqrt((double) x * x + (double) z * z) < radius / 2;
					z = random.nextInt(radius * 2) - radius) {
				x = random.nextInt(radius * 2) - radius;
			}
			if (world.biomeId(x, z) != OCEAN_BIOME) break;
		}
		return new int[] { x, z };
	}

	/**
	 * Canonical {@code aps.getRunegateDestinationCoords:474-533}, rune-gate
	 * arrival only, after rune seed/domain selection supplies x/z. Ordinary
	 * cross-dimensional portals use acj instead; this is not their exit search.
	 */
	public static int[] findRunegateArrival(ArrivalWorld world, int dimensionId, int x, int z) {
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
			world.ensureChunk((x >> 4) + dx, (z >> 4) + dz);
		if (dimensionId == NETHER) {
			int y = 0;
			while (++y < 254) {
				if (world.airOrPassable(x, y, z, false)) {
					y++;
					if (world.airOrPassable(x, y, z, false)
							&& !world.airOrPassable(x, y - 2, z, false)
							&& !world.lava(x, y - 2, z) && !world.lava(x, y - 1, z))
						return new int[] {x, y - 1, z};
				}
			}
		} else if (dimensionId == UNDERWORLD) {
			for (int y = 253; y > 0; y--) {
				if (world.airOrPassable(x, y, z, false)
						&& world.airOrPassable(x, y + 1, z, false)
						&& !world.airOrPassable(x, y - 1, z, false)
						&& !world.lava(x, y - 1, z) && !world.ceilingBedrock(x, y - 1, z))
					return new int[] {x, y, z};
			}
		} else if (dimensionId == OVERWORLD) {
			for (int y = 255; y > 0; y--) {
				if (world.airOrPassable(x, y, z, false)
						&& world.airOrPassable(x, --y, z, false)) {
					while (y > 0 && world.airOrPassable(x, y - 1, z, false)) y--;
					if (y == 0) y = 64;
					return new int[] {x, y, z};
				}
			}
		}
		if (!world.airOrPassable(x, 64, z, true)) world.makeSafe(x, 64, z);
		if (!world.airOrPassable(x, 65, z, true)) world.makeSafe(x, 65, z);
		return new int[] {x, 64, z};
	}
}
