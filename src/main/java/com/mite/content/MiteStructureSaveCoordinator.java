package com.mite.content;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Canonical amr shared loaded-list adapter for all structure owners in one save root.
 * Registration order is first successful candidate registration order; it is never sorted.
 *
 * <p>The list is intentionally index-traversed. This preserves the original behavior in
 * which an owner appended while a flush is in progress is visible to that same flush.
 */
public final class MiteStructureSaveCoordinator {
	private final Map<String, MiteStructureStorage> owners = new HashMap<>();
	private final List<MiteStructureStorage> loaded = new ArrayList<>();

	/** Register after the disk/Features Exception boundary, before live reconstruction. */
	public synchronized void register(MiteStructureStorage storage) {
		if (storage == null) throw new IllegalArgumentException("MiteStructureSaveCoordinator: null storage");
		String key = key(storage.worldId(), storage.structureName());
		MiteStructureStorage previous = this.owners.put(key, storage);
		if (previous != null && previous != storage) this.loaded.remove(previous);
		if (previous != storage && !this.loaded.contains(storage)) this.loaded.add(storage);
	}

	/** Remove only this exact owner; a replacement under the same key remains registered. */
	public synchronized void unregister(MiteStructureStorage storage) {
		if (storage == null) return;
		String key = key(storage.worldId(), storage.structureName());
		if (this.owners.get(key) == storage) this.owners.remove(key);
		this.loaded.remove(storage);
	}

	/**
	 * Canonical amr.a(): index-based live traversal. Storage.save() owns the per-store
	 * Exception/dirty-clear boundary; Error escapes and stops traversal of later owners.
	 */
	public synchronized void saveAll() {
		for (int i = 0; i < this.loaded.size(); i++) {
			this.loaded.get(i).save();
		}
	}

	public synchronized int size() {
		return this.loaded.size();
	}

	public synchronized boolean contains(String worldId, String structureName) {
		return this.owners.containsKey(key(worldId, structureName));
	}

	public synchronized MiteStructureStorage storage(String worldId, String structureName) {
		return this.owners.get(key(worldId, structureName));
	}

	private static String key(String worldId, String structureName) {
		if (worldId == null || structureName == null) {
			throw new IllegalArgumentException("MiteStructureSaveCoordinator: owner identity must be non-null");
		}
		return worldId + '\u0000' + structureName;
	}
}
