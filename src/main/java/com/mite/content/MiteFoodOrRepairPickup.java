package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** R196 og.c():633-666, og.onFoodEaten and rp/EntityLivestock overrides. */
public final class MiteFoodOrRepairPickup {
	private MiteFoodOrRepairPickup() {
	}

	/** R196 ss.canBePickedUpBy:201-216; eligibility is checked at pickup, not path selection. */
	public static boolean canPickUp(ServerLevel level, Mob self, ItemEntity item) {
		if (item.isRemoved() || item.hasPickUpDelay()) {
			return false;
		}
		if (item.isOnFire() && !self.fireImmune()) {
			return false;
		}
		if (MiteBlockCarryable.isNonCarryableBlockItem(item.getItem())) {
			return false;
		}
		return MiteRaycast.canRaycastToEntity(level, item.getBoundingBox().getCenter(), self);
	}

	/** og.tryPickUpItems:470-473 excludes these non-equipment items before the food/repair phase. */
	public static boolean isFoodOrRepairItem(Mob self, ItemStack stack) {
		return MiteMoveToFoodItemGoal.isFoodItem(self, stack) || MiteRepairPickup.isRepairItem(self, stack);
	}

	/** Returns true after one food/repair pickup; the caller must then break its item loop. */
	public static boolean tryPickUp(Mob self, ItemEntity item, boolean refrainsFromEating) {
		ItemStack stack = item.getItem();
		if (!refrainsFromEating && MiteMoveToFoodItemGoal.willEat(self, stack)) {
			onFoodEaten(self, stack);
		} else if (MiteRepairPickup.willUseForRepair(self, stack)) {
			self.heal(self.getMaxHealth() * 0.5F);
		} else {
			return false;
		}

		((MiteRepairPickup) self).mite$setRepairPickupCooldown(400);
		MiteItemPickup.tail(self, item);
		((MiteDespawnCounter) self).mite$refreshDespawnCounter(-2400);
		return true;
	}

	/** Shared by player feeding (rp:259-265) and ground pickup (og:641-644). */
	public static void onFoodEaten(Mob self, ItemStack stack) {
		// EntityLivestock:329-334 adds food before rp.onFoodEaten attempts love.
		boolean livestock = MiteLivestock.isR196Livestock(self);
		if (livestock) {
			((MiteLivestock) self).mite$addFood(0.5F);
		}
		// rp:275-281, rp.bX:289-295, EntityLivestock.bX:338-342; yc.bo is rotten flesh.
		if (self instanceof Animal animal && !stack.is(Items.ROTTEN_FLESH)
				&& (!livestock || ((MiteLivestock) self).mite$isWell())
				&& !(self.getHealth() < self.getMaxHealth())) {
			animal.setInLove(null);
		}
		// og.onFoodEaten:1316-1319: undead do not heal from food.
		if (!self.isInvertedHealAndHarm()) {
			self.heal(self.getMaxHealth() * 0.5F);
		}
	}
}
