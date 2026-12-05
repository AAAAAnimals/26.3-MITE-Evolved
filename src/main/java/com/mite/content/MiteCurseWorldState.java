package com.mite.content;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** WorldInfoShared.curses: one ordered username-indexed table shared by all dimensions. */
public final class MiteCurseWorldState extends SavedData {
	public static final Codec<MiteCurseWorldState> CODEC = Codec.STRING.xmap(MiteCurseWorldState::read, MiteCurseWorldState::write);
	public static final SavedDataType<MiteCurseWorldState> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mite", "curses"), MiteCurseWorldState::new, CODEC, DataFixTypes.LEVEL);
	private final List<Entry> entries = new ArrayList<>();

	public static final class Entry {
		public final String username;
		public final UUID witch;
		public final int id;
		public final long realizeAt;
		public boolean realized;
		public boolean known;
		public boolean effectLearned;
		public Entry(String username, UUID witch, int id, long realizeAt, boolean realized, boolean known) {
			this.username = username; this.witch = witch; this.id = id; this.realizeAt = realizeAt;
			this.realized = realized; this.known = known;
		}
	}

	public static MiteCurseWorldState of(Level level) {
		return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	public Entry forUsername(String username) {
		for (Entry entry : entries) if (entry.username.equals(username)) return entry;
		return null;
	}

	public boolean pending(String username) {
		Entry entry = forUsername(username);
		return entry != null && !entry.realized;
	}

	public void add(Entry entry) { entries.add(entry); setDirty(); }
	public void removeWitch(UUID witch) {
		if (entries.removeIf(entry -> entry.witch.equals(witch))) setDirty();
	}
	public void removePlayer(String username) {
		if (entries.removeIf(entry -> entry.username.equals(username))) setDirty();
	}

	/** WorldInfoShared:176-190: six persisted fields; learned-effect latch reloads FROM known. */
	private static MiteCurseWorldState read(String serialized) {
		MiteCurseWorldState state = new MiteCurseWorldState();
		if (!serialized.isEmpty()) for (String encoded : serialized.split("\\|")) {
			String[] fields = encoded.split(":");
			Entry entry = new Entry(fields[0], UUID.fromString(fields[1]), Integer.valueOf(fields[2]),
					Long.valueOf(fields[3]), Boolean.valueOf(fields[4]), Boolean.valueOf(fields[5]));
			entry.effectLearned = entry.known;
			state.entries.add(entry);
		}
		return state;
	}

	/** WorldInfoShared:296-314: preserve insertion order and case-sensitive username identity. */
	private String write() {
		StringBuilder value = new StringBuilder();
		for (Entry entry : entries) {
			if (!value.isEmpty()) value.append('|');
			value.append(entry.username).append(':').append(entry.witch).append(':').append(entry.id)
					.append(':').append(entry.realizeAt).append(':').append(entry.realized).append(':').append(entry.known);
		}
		return value.toString();
	}
}
