package com.mite.content;

import com.mite.food.MiteFoodData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** Weak-attack intent for of:687-698. Each recipient Invocation owns its full result, not this attack scope. */
public final class R196WeakStrike {
	private R196WeakStrike() { }
	private static final ThreadLocal<Frame> ACTIVE = new ThreadLocal<>();
	/** Compatibility observation; the authoritative result belongs to a damage Invocation. */
	public interface KnockbackState { boolean mite$entityWasKnockedBack(); }
	public record Frame(Player attacker, Entity target) { }
	public static Frame enter(Player attacker, Entity target) {
		Frame previous = ACTIVE.get();
		ACTIVE.set(new Frame(attacker, target));
		return previous;
	}
	public static void restore(Frame previous) { if (previous == null) ACTIVE.remove(); else ACTIVE.set(previous); }
	public static Frame applicable(LivingEntity target, DamageSource source) {
		Frame frame = ACTIVE.get();
		// nb:76-85: melee excludes projectile and indirect sources, independent of damage amount.
		return frame != null && frame.target() == target && source.getEntity() == frame.attacker()
				&& source.isDirect() && !source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)
				&& weak(frame.attacker()) ? frame : null;
	}
	/**
	 * of:2545-2548 {@code isHoldingItemThatPreventsHandDamage()} == {@code held != null && held.preventsHandDamage()}.
	 *
	 * <p>Port mapping of the R196 item flag {@code yc.preventsHandDamage}: every item whose {@link MiteToolStats}
	 * resolves (i.e. has a canonical tool family) plus the two bare handle materials (stick / bone). This is the exact
	 * predicate that og:1691 uses to gate melee back-damage, so it is exposed publicly instead of staying private
	 * inside {@link #weak(Player)}.</p>
	 */
	public static boolean preventsHandDamage(Player player) {
		var held = player.getMainHandItem();
		return !held.isEmpty() && (MiteToolStats.of(held) != null || held.is(Items.STICK) || held.is(Items.BONE));
	}
	public static boolean weak(Player player) {
		boolean hasFoodEnergy = !(player.getFoodData() instanceof MiteFoodData food) || food.mite$stats().hasFoodEnergy();
		return !preventsHandDamage(player) && (player.getHealth() < 2.0F || !hasFoodEnergy
				|| player.getAttributeValue(Attributes.ATTACK_DAMAGE) < 1.0);
	}
}
