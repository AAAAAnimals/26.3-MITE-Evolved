package com.mite.content;

import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/** Exact mutable result algebra from R196 EntityDamageResult:1-181. No attack results are merged. */
public final class R196EntityDamageResult {
	public final Entity entity;
	private boolean entityWasAffected;
	private boolean entityWasKnockedBack;
	private boolean entityLostHealth;
	private boolean entityWasDestroyed;
	private float amountOfHealthLost;
	private boolean entityHeldItemWasAffected;
	private boolean entityHeldItemLostDurability;
	private boolean entityHeldItemWasDestroyed;
	private boolean entityArmorWasAffected;
	private boolean entityArmorLostDurability;
	private boolean entityArmorWasDestroyed;
	private float healthBefore;

	public R196EntityDamageResult(Entity entity) { this.entity = entity; }

	public boolean entityWasNegativelyAffected() {
		return entityWasKnockedBack || entityLostHealth || entityWasDestroyed
				|| entityHeldItemLostDurability || entityHeldItemWasDestroyed
				|| entityArmorLostDurability || entityArmorWasDestroyed;
	}
	public boolean entityWasNegativelyAffectedButNotDestroyed() {
		return entityWasNegativelyAffected() && !entityWasDestroyed();
	}
	public R196EntityDamageResult setEntityWasAffected() { entityWasAffected = true; return this; }
	public boolean entityWasAffected() { return entityWasAffected; }
	public R196EntityDamageResult setEntityWasKnockedBack() {
		entityWasKnockedBack = true; return setEntityWasAffected();
	}
	public boolean entityWasKnockedBack() { return entityWasKnockedBack; }
	public R196EntityDamageResult setEntityLostHealth(float amount) {
		if (amount <= 0.0F) return this;
		entityLostHealth = true;
		amountOfHealthLost = amount;
		return setEntityWasAffected();
	}
	public void startTrackingHealth(float healthBefore) { this.healthBefore = healthBefore; }
	public R196EntityDamageResult finishTrackingHealth(float healthAfter) {
		float amountLost = healthBefore - healthAfter;
		if (amountLost < 0.0F) return setEntityWasAffected();
		return amountLost == 0.0F ? this : setEntityLostHealth(amountLost);
	}
	public boolean entityLostHealth() { return entityLostHealth; }
	public float getAmountOfHealthLost() { return amountOfHealthLost; }
	public R196EntityDamageResult setEntityWasDestroyed() {
		entityWasDestroyed = true; return setEntityWasAffected();
	}
	public boolean entityWasDestroyed() { return entityWasDestroyed; }
	public boolean entityLostHealthButWasNotDestroyed() { return entityLostHealth() && !entityWasDestroyed(); }
	public R196EntityDamageResult setEntityArmorWasAffected() {
		entityArmorWasAffected = true; return setEntityWasAffected();
	}
	public boolean entityArmorWasAffected() { return entityArmorWasAffected; }
	public R196EntityDamageResult setEntityArmorLostDurability() {
		entityArmorLostDurability = true; return setEntityArmorWasAffected();
	}
	public boolean entityArmorLostDurability() { return entityArmorLostDurability; }
	public R196EntityDamageResult setEntityArmorWasDestroyed() {
		entityArmorWasDestroyed = true; return setEntityArmorWasAffected();
	}
	public boolean entityArmorWasDestroyed() { return entityArmorWasDestroyed; }
	public R196EntityDamageResult setEntityHeldItemWasAffected() {
		entityHeldItemWasAffected = true; return setEntityWasAffected();
	}
	public boolean entityHeldItemWasAffected() { return entityHeldItemWasAffected; }
	public R196EntityDamageResult setEntityHeldItemLostDurability() {
		entityHeldItemLostDurability = true; return setEntityHeldItemWasAffected();
	}
	public boolean entityHeldItemLostDurability() { return entityHeldItemLostDurability; }
	public R196EntityDamageResult setEntityHeldItemWasDestroyed() {
		entityHeldItemWasDestroyed = true; return setEntityHeldItemWasAffected();
	}
	public boolean entityHeldItemWasDestroyed() { return entityHeldItemWasDestroyed; }
	public boolean hadNoEffect() {
		return !entityWasAffected && !entityHeldItemWasAffected && !entityArmorWasAffected;
	}
	public R196EntityDamageResult applyHeldItemDamageResult(@Nullable ItemResult result) {
		if (result != null) {
			if (result.itemLostDurability()) setEntityHeldItemLostDurability();
			if (result.itemWasDestroyed()) setEntityHeldItemWasDestroyed();
		}
		return this;
	}
	public R196EntityDamageResult applyArmorDamageResult(@Nullable ItemResult result) {
		if (result != null) {
			if (result.itemLostDurability()) setEntityArmorLostDurability();
			if (result.itemWasDestroyed()) setEntityArmorWasDestroyed();
		}
		return this;
	}

	/** Frozen evidence; negative is evaluated by the existing canonical OR above. */
	public record Snapshot(Entity entity, boolean entityWasAffected, boolean entityWasKnockedBack,
			boolean entityLostHealth, boolean entityWasDestroyed, float amountOfHealthLost,
			boolean entityHeldItemWasAffected, boolean entityHeldItemLostDurability,
			boolean entityHeldItemWasDestroyed, boolean entityArmorWasAffected,
			boolean entityArmorLostDurability, boolean entityArmorWasDestroyed,
			boolean entityWasNegativelyAffected) { }
	public Snapshot freeze() {
		return new Snapshot(entity, entityWasAffected, entityWasKnockedBack, entityLostHealth,
				entityWasDestroyed, amountOfHealthLost, entityHeldItemWasAffected,
				entityHeldItemLostDurability, entityHeldItemWasDestroyed, entityArmorWasAffected,
				entityArmorLostDurability, entityArmorWasDestroyed, entityWasNegativelyAffected());
	}

	/** R196 ItemDamageResult: two independent flags; destroying never implies durability loss. */
	public static final class ItemResult {
		private boolean itemLostDurability;
		private boolean itemWasDestroyed;
		public ItemResult setItemLostDurability() { itemLostDurability = true; return this; }
		public ItemResult setItemWasDestroyed() { itemWasDestroyed = true; return this; }
		public boolean itemLostDurability() { return itemLostDurability; }
		public boolean itemWasDestroyed() { return itemWasDestroyed; }
	}
}
