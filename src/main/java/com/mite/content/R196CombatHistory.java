package com.mite.content;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * na:16-38,79-147 / mz:1-40. A transient, exact three-argument combat history.
 * healthAfterCallback is stored as supplied; it is never reconstructed as health-before or health lost.
 * Native death messages, score attribution and stats still require explicit consumers of this history.
 */
public final class R196CombatHistory {
	public interface Accessor { R196CombatHistory mite$combatHistory(); }
	public record Entry(DamageSource source, int tick, float healthAfterCallback, float amount,
			@Nullable String fallSuffix, float fallDistance) {
		public boolean causedByLivingEntity() { return source.getEntity() instanceof LivingEntity; }
		public float effectiveFallDistance() {
			return source.is(DamageTypes.FELL_OUT_OF_WORLD) ? Float.MAX_VALUE : fallDistance;
		}
	}

	private final List<Entry> entries = new ArrayList<>();
	private int lastDamageTick;
	private boolean hasLivingDamage;
	private boolean hasDamage;

	/** na:30-38: lazy timeout check precedes environment sampling and insertion, not a per-tick reset. */
	public void record(DamageSource source, int tick, float healthAfterCallback, float amount,
			@Nullable String fallSuffix, float fallDistance) {
		recheck(tick);
		Entry entry = new Entry(source, tick, healthAfterCallback, amount, fallSuffix, fallDistance);
		entries.add(entry);
		lastDamageTick = tick;
		hasDamage = true;
		hasLivingDamage |= entry.causedByLivingEntity();
	}

	/** na:139-145: strict >100 or >300; integer subtraction and lazy lifetime are preserved. */
	public void recheck(int tick) {
		int timeout = hasLivingDamage ? 300 : 100;
		if (hasDamage && tick - lastDamageTick > timeout) {
			entries.clear();
			hasDamage = false;
			hasLivingDamage = false;
		}
	}

	public List<Entry> entries() { return List.copyOf(entries); }

	/** na:79-97 chooses the greatest SINGLE hit, not summed damage; first equal hit wins. */
	public @Nullable LivingEntity killer() {
		LivingEntity living = null;
		Player player = null;
		float greatestLiving = 0.0F, greatestPlayer = 0.0F;
		for (Entry entry : entries) {
			if (entry.source.getEntity() instanceof Player candidate && (player == null || entry.amount > greatestPlayer)) {
				greatestPlayer = entry.amount;
				player = candidate;
			}
			if (entry.source.getEntity() instanceof LivingEntity candidate && (living == null || entry.amount > greatestLiving)) {
				greatestLiving = entry.amount;
				living = candidate;
			}
		}
		return player != null && greatestPlayer >= greatestLiving / 3.0F ? player : living;
	}

	/** na:100-128. The original byte threshold remains zero; do not silently repair its dead branch. */
	public @Nullable Entry fallLocationEntry() {
		Entry largestFallPrevious = null;
		Entry suffixEntry = null;
		byte suffixThreshold = 0;
		float greatestFall = 0.0F;
		for (int i = 0; i < entries.size(); i++) {
			Entry entry = entries.get(i);
			Entry previous = i > 0 ? entries.get(i - 1) : null;
			if ((entry.source.is(DamageTypes.FALL) || entry.source.is(DamageTypes.FELL_OUT_OF_WORLD))
					&& entry.effectiveFallDistance() > 0.0F
					&& (largestFallPrevious == null || entry.effectiveFallDistance() > greatestFall)) {
				largestFallPrevious = i > 0 ? previous : entry;
				greatestFall = entry.effectiveFallDistance();
			}
			if (entry.fallSuffix != null && (suffixEntry == null || entry.amount > suffixThreshold)) suffixEntry = entry;
		}
		if (greatestFall > 5.0F && largestFallPrevious != null) return largestFallPrevious;
		return suffixThreshold > 5 && suffixEntry != null ? suffixEntry : null;
	}
}
