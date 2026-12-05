package com.mite.content;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Canonical amr loading/flushing for an owner-bound structure store.
 * The live owner boundary remains; Features snapshots and the dirty flag follow ais/all/ain.
 * Disk data uses the original R196 named-compound/GZIP/128-id format, including outer data.
 */
public final class MiteStructureStorage {
	private final String worldId;
	private final String structureName;
	private final Path file;
	private final MiteStructureSaveCoordinator coordinator;
	private MiteStructureStore store;

	public MiteStructureStore store() {
		synchronized (this.monitor()) { return this.store; }
	}

	public MiteStructureStorage(String worldId, String structureName, Path file) {
		this(worldId, structureName, file, null);
	}

	public MiteStructureStorage(String worldId, String structureName, Path file, MiteStructureSaveCoordinator coordinator) {
		this.worldId = worldId;
		this.structureName = structureName;
		this.file = file;
		this.coordinator = coordinator;
	}

	private Object monitor() {
		return this.coordinator != null ? this.coordinator : this;
	}

	public MiteStructureStore open() {
		synchronized (this.monitor()) {
			if (this.store != null) return this.store;
			// amr constructs var3 before its disk/Features catch.
			MiteStructureStore candidate = new MiteStructureStore(this.worldId, this.structureName);
			try {
				if (Files.exists(this.file)) {
					var input = Files.newInputStream(this.file);
					MiteStructureTag disk = MiteR196StructureNbtCodec.readCompressed(input).value();
					input.close(); // amr:38-41 closes the raw stream before reading the data compound.
					Object data = disk.rawValues().get("data");
					if (data == null && !disk.contains("data")) data = new MiteStructureTag();
					candidate.readFeatures((MiteStructureTag) data);
				}
			} catch (Exception failure) {
				// amr:43-45: disk/ais failure is logged; the candidate is still registered below.
				com.mite.MiteMod.LOGGER.error("[mite] MiteStructureStorage failure", failure);
			}
			// amr:48-51: cache/register after the loader catch, before live reconstruction.
			this.store = candidate;
			if (this.coordinator != null) this.coordinator.register(this);
			// ain:148-159 is outside amr's loader catch. A later Error retains this candidate.
			candidate.readStarts();
			return this.store;
		}
	}

	public void save() {
		synchronized (this.monitor()) {
			if (this.store == null) throw new IllegalStateException("MiteStructureStorage: not opened");
			if (!this.store.worldId().equals(this.worldId) || !this.store.structureName().equals(this.structureName)) {
				throw new IllegalStateException("MiteStructureStorage: live owner identity mismatch");
			}
			if (!this.store.isDirty()) return;
			try {
				Path parent = this.file.getParent();
				if (parent != null) Files.createDirectories(parent);
				MiteStructureTag saved = this.store.serialize();
				MiteStructureTag disk = new MiteStructureTag();
				disk.putCompound("data", saved); // amr:84-87 -> ais:14-15 -> Features snapshots.
				// amr opens/truncates the destination before creating the GZIP stream; no temp commit.
				var output = Files.newOutputStream(this.file);
				MiteR196StructureNbtCodec.writeCompressed(new MiteR196StructureNbtCodec.NamedCompound("", disk), output);
				output.close();
			} catch (Exception failure) {
				// amr:79-95 catches Exception; amr:74 then clears dirty even after that caught failure.
				com.mite.MiteMod.LOGGER.error("[mite] MiteStructureStorage failure", failure);
			}
			this.store.clearDirty();
		}
	}

	public void close() {
		synchronized (this.monitor()) {
			this.store = null;
			if (this.coordinator != null) this.coordinator.unregister(this);
		}
	}
	public boolean isOpen() {
		synchronized (this.monitor()) { return this.store != null; }
	}
	public String worldId() { return this.worldId; }
	public String structureName() { return this.structureName; }
	public Path file() { return this.file; }
}
