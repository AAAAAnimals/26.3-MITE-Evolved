package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Per-fortress mutable component pools corresponding to R196 {@code ahg}
 * fields {@code c}/{@code d} and {@code ahd.c} counters.
 *
 * <p>This is preparation state only.  It is deliberately not wired into
 * world generation until the R196 {@code agq}, {@code ahc}, and all
 * {@code agp} component constructors are present.</p>
 */
public final class MiteNetherFortressComponentPools {
	public record Entry(String canonicalClass, int weight, int maximumCount, boolean allowConsecutive,
			int count) {
		private Entry withCount(int value) {
			return new Entry(canonicalClass, weight, maximumCount, allowConsecutive, value);
		}
		private boolean available(int depth) {
			return (maximumCount == 0 || count < maximumCount) && depth <= 30;
		}
	}

	private final List<Entry> bridge;
	private final List<Entry> castle;
	private String lastClass;

	private MiteNetherFortressComponentPools(List<MiteNetherFortressRules.ComponentRule> bridge,
			List<MiteNetherFortressRules.ComponentRule> castle) {
		this.bridge = fresh(bridge);
		this.castle = fresh(castle);
	}

	public static MiteNetherFortressComponentPools fresh() {
		return new MiteNetherFortressComponentPools(
				MiteNetherFortressRules.BRIDGE_COMPONENTS,
				MiteNetherFortressRules.CASTLE_COMPONENTS);
	}

	private static List<Entry> fresh(List<MiteNetherFortressRules.ComponentRule> rules) {
		List<Entry> result = new ArrayList<>(rules.size());
		for (var rule : rules) {
			result.add(new Entry(rule.canonicalClass(), rule.weight(), rule.maximumCount(),
					rule.allowConsecutive(), 0));
		}
		return result;
	}

	/** R196 {@code ahg}: both lists have their counters reset for each start. */
	public void reset() {
		bridge.clear();
		bridge.addAll(fresh(MiteNetherFortressRules.BRIDGE_COMPONENTS));
		castle.clear();
		castle.addAll(fresh(MiteNetherFortressRules.CASTLE_COMPONENTS));
		lastClass = null;
	}

	/** R196 ahc:33-78, including fall-through after a failed constructor. */
	public MiteStructurePiece create(boolean castlePool, List<MiteStructurePiece> pieces,
			Random random, int x, int y, int z, int orientation, int depth) {
		List<Entry> entries = castlePool ? castle : bridge;
		int total = 0;
		boolean limitedRemaining = false;
		for (Entry entry : entries) {
			total += entry.weight();
			if (entry.maximumCount() > 0 && entry.count() < entry.maximumCount()) limitedRemaining = true;
		}
		if (!limitedRemaining) total = -1;
		for (int attempt = 0; attempt < 5 && total > 0 && depth <= 30; attempt++) {
			int pick = random.nextInt(total);
			for (int i = 0; i < entries.size(); i++) {
				Entry entry = entries.get(i);
				pick -= entry.weight();
				if (pick < 0) {
					if (!entry.available(depth) || (entry.canonicalClass().equals(lastClass) && !entry.allowConsecutive())) break;
					MiteStructurePiece piece = MiteNetherFortressDispatcher.create(entry.canonicalClass(), pieces,
							random, x, y, z, orientation, depth);
					if (piece != null) {
						Entry accepted = entry.withCount(entry.count() + 1);
						lastClass = entry.canonicalClass();
						if (accepted.maximumCount() != 0 && accepted.count() >= accepted.maximumCount()) entries.remove(i);
						else entries.set(i, accepted);
						return piece;
					}
				}
			}
		}
		return MiteNetherFortressEnd.create(pieces, random, x, y, z, orientation, depth);
	}

	public List<Entry> bridge() { return List.copyOf(bridge); }
	public List<Entry> castle() { return List.copyOf(castle); }
}
