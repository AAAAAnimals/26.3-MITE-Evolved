package com.mite.content;

import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Owns one R196 fortress generator per live world identity.
 *
 * <p>This is deliberately an explicit binding boundary: {@code aep.a} prepares
 * starts across a +8 chunk range and {@code ain} persists them by world. A
 * generation-region object or a seed-only key is insufficient and is rejected
 * by the caller until a real {@link MiteStructureWorld} is supplied.</p>
 */
public final class MiteNetherFortressBinding {
	private static final Map<Object, Entry> LIVE = new IdentityHashMap<>();

	private static final class Entry {
		final MiteNetherFortressGenerator generator;
		final MiteStructureStorage storage;
		final MiteStructureWorld source;

		Entry(MiteNetherFortressGenerator generator, MiteStructureStorage storage, MiteStructureWorld source) {
			this.generator = generator;
			this.storage = storage;
			this.source = source;
		}
	}

	private MiteNetherFortressBinding() { }

	/** Bind once during ServerLevel LOAD, before any population callback. */
	public static synchronized void bind(Object worldIdentity, String worldId, MiteStructureWorld source, Path dataDir,
			MiteStructureSaveCoordinator coordinator) {
		if (worldIdentity == null || source == null || worldId == null || dataDir == null)
			throw new IllegalArgumentException("Fortress binding requires world identity, world source, world id and data directory");
		if (!worldId.equals(source.worldId())) throw new IllegalArgumentException("Fortress world identity mismatch");
		if (LIVE.containsKey(worldIdentity)) return;
		MiteNetherFortressGenerator generator = new MiteNetherFortressGenerator();
		MiteStructureStorage storage = new MiteStructureStorage(worldId, "Fortress", dataDir.resolve("fortress.dat"), coordinator);
		generator.bindStorage(storage);
		LIVE.put(worldIdentity, new Entry(generator, storage, source));
	}

	/** aep.d:190 -> aer: prepare during terrain generation, before population. */
	public static synchronized void prepare(Object worldIdentity, int chunkX, int chunkZ) {
		Entry entry = LIVE.get(worldIdentity);
		if (entry == null) throw new IllegalStateException("Nether fortress world binding missing");
		entry.generator.prepare(entry.source, chunkX, chunkZ);
	}

	/** aep.a:326 -> ain.a:36-50: placement only, using already prepared starts. */
	public static synchronized boolean populate(Object worldIdentity, MiteStructurePlacementWorld placement,
			java.util.Random populationRandom, int chunkX, int chunkZ) {
		Entry entry = LIVE.get(worldIdentity);
		if (entry == null) throw new IllegalStateException("Nether fortress world binding missing");
		return entry.generator.populate(entry.source, placement, populationRandom, chunkX, chunkZ);
	}

	/** R196 aep spawn list lookup: ain.b(x,y,z), then bricks and ain.d(x,y,z). */
	public static synchronized boolean isFortressSpawn(Object worldIdentity, int x, int y, int z,
			java.util.function.BooleanSupplier netherBricksBelow) {
		Entry entry = LIVE.get(worldIdentity);
		if (entry == null) return false;
		entry.generator.loadStarts(entry.source);
		for (MiteStructureStart start : entry.generator.store().view().values()) {
			if (start.isValid() && start.boundingBox().intersects2D(x, z, x, z)) {
				for (MiteStructurePiece piece : start.children()) {
					if (piece.boundingBox().contains(x, y, z)) return true;
				}
			}
		}
		// ain.d:75-78 deliberately returns for the FIRST valid start, even when false.
		for (MiteStructureStart start : entry.generator.store().view().values()) {
			if (start.isValid()) return start.boundingBox().intersects2D(x, z, x, z) && netherBricksBelow.getAsBoolean();
		}
		return false;
	}

	/** Save the owned structure store before world chunks are written. */
	public static synchronized void save(Object worldIdentity) {
		Entry entry = LIVE.get(worldIdentity);
		if (entry != null && entry.generator.store() != null) entry.generator.saveStore();
	}

	/** Close and discard only the exact world identity. */
	public static synchronized void unbind(Object worldIdentity) {
		Entry entry = LIVE.remove(worldIdentity);
		if (entry != null) entry.generator.closeStore();
	}
}
