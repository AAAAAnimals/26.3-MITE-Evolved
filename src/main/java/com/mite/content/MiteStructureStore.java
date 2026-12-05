package com.mite.content;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Canonical ain.d live starts plus ais.Features serialized snapshots and all's dirty flag.
 * The owner identity is kept by the live storage binding; it is not an extra on-disk admission gate.
 */
public final class MiteStructureStore {
	private final String worldId;
	private final String structureName;
	private final Map<Long, MiteStructureStart> starts = new HashMap<>();
	private MiteStructureTag features = new MiteStructureTag();
	private boolean dirty;

	public MiteStructureStore(String worldId, String structureName) {
		if (worldId == null || worldId.isEmpty()) {
			throw new IllegalArgumentException("MiteStructureStore: worldId must be non-empty");
		}
		if (structureName == null || structureName.isEmpty()) {
			throw new IllegalArgumentException("MiteStructureStore: structureName must be non-empty");
		}
		this.worldId = worldId;
		this.structureName = structureName;
	}

	public String worldId() { return this.worldId; }
	public String structureName() { return this.structureName; }
	public java.util.Collection<MiteStructureStart> all() { return this.starts.values(); }
	public boolean contains(int cx, int cz) { return this.starts.containsKey(MiteStructureChunkCoord.pack(cx, cz)); }
	public MiteStructureStart get(int cx, int cz) { return this.starts.get(MiteStructureChunkCoord.pack(cx, cz)); }
	public int size() { return this.starts.size(); }

	/** ain:20-22: insert the live start before serializing it, even if serialization then fails. */
	public void put(int cx, int cz, MiteStructureStart start) {
		this.starts.put(MiteStructureChunkCoord.pack(cx, cz), start);
		this.update(cx, cz, start);
	}

	/** ain:165-168 / ais:18-25: replace one snapshot, then mark dirty; no disk write here. */
	public void update(int cx, int cz, MiteStructureStart start) {
		MiteStructureTag record = start.serialize(cx, cz);
		this.features.putCompound("[" + cx + "," + cz + "]", record);
		this.dirty = true;
	}

	public boolean isDirty() { return this.dirty; }
	void clearDirty() { this.dirty = false; }

	/** HashMap iteration order, as in ain.d. Unknown starts remain nullable entries. */
	public Map<Long, MiteStructureStart> view() {
		return Collections.unmodifiableMap(this.starts);
	}

	/** ais.b:14-15 writes the saved Features snapshots, never reserializes the live map. */
	public MiteStructureTag serialize() {
		MiteStructureTag root = new MiteStructureTag();
		root.putCompound("Features", this.features);
		return root;
	}

	/** ais.a:9-10 / by.l:178-183. The disk-loader catch ends before ain reconstructs starts. */
	void readFeatures(MiteStructureTag root) {
		if (!root.contains("Features")) {
			this.features = new MiteStructureTag();
		} else if (root.rawValues().get("Features") instanceof MiteStructureTag compound) {
			this.features = compound;
		} else {
			throw new ClassCastException("MiteStructureStore: expected compound at 'Features'");
		}
	}

	/** ain:148-159: skip noncompounds/missing coordinates; preserve preceding inserts on later failure. */
	void readStarts() {
		for (Object value : this.features.rawValues().values()) {
			if (!(value instanceof MiteStructureTag t) || !t.contains("ChunkX") || !t.contains("ChunkZ")) continue;
			int cx = t.requireInt("ChunkX");
			int cz = t.requireInt("ChunkZ");
			String id = t.requireString("id");
			MiteStructureStart start = MiteStructureRegistry.createStart(id);
			if (start == null) {
				System.getLogger(MiteStructureStore.class.getName()).log(System.Logger.Level.WARNING,
						"Skipping Structure with id " + id);
			} else {
				start.read(t);
			}
			this.starts.put(MiteStructureChunkCoord.pack(cx, cz), start);
		}
	}

	public void read(MiteStructureTag root) {
		this.readFeatures(root);
		this.readStarts();
	}
}
