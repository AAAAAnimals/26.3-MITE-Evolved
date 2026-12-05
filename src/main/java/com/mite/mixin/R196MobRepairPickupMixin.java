package com.mite.mixin;

import com.mite.content.MiteFoodOrRepairPickup;
import com.mite.content.MitePickupCooldown;
import com.mite.content.MiteRepairPickup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 og.c():621-671: food and repair pickup share one entity-owned cooldown.
 * Mob.aiStep TAIL follows super.aiStep (including AI) and vanilla equipment looting,
 * matching og.c():611-619 before the cooldown/pickup phase at :621-671.
 */
@Mixin(Mob.class)
public abstract class R196MobRepairPickupMixin extends LivingEntity implements MiteRepairPickup {
	@Unique private boolean mite$equippedThisScan;

	@Inject(method = "aiStep", at = @At("HEAD"))
	private void mite$beginEquipmentScan(CallbackInfo ci) { this.mite$equippedThisScan = false; }

	/** og:462: equipment has a ten-tick offset gate; food/repair retains its separate phase below. */
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Mob;canPickUpLoot()Z"))
	private boolean mite$equipmentCadence(boolean allowed) {
		Mob self = (Mob)(Object)this;
		return allowed && (self.tickCount + self.getId() * 47) % 10 == 0;
	}

	/** og:465 only tests alive stack identity; its equipment scan does not inspect ss pickup delay. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/ItemEntity;hasPickUpDelay()Z"))
	private boolean mite$equipmentIgnoresDelay(ItemEntity item,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original) { return false; }

	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Mob;pickUpItem(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/item/ItemEntity;)V"))
	private void mite$oneEquipmentPickup(Mob self, ServerLevel level, ItemEntity item,
			com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		if (this.mite$equippedThisScan) return;
		int count = item.getItem().getCount();
		original.call(self, level, item);
		this.mite$equippedThisScan = item.isRemoved() || item.getItem().getCount() < count;
	}
	@Unique
	private final MitePickupCooldown mite$foodOrRepairPickupCooldown = new MitePickupCooldown();

	protected R196MobRepairPickupMixin(net.minecraft.world.entity.EntityType<? extends LivingEntity> type,
			net.minecraft.world.level.Level level) {
		super(type, level);
	}

	@Override
	public int mite$getRepairPickupCooldown() {
		return this.mite$foodOrRepairPickupCooldown.getRemainingTicks();
	}

	@Override
	public void mite$setRepairPickupCooldown(int value) {
		this.mite$foodOrRepairPickupCooldown.restart(value);
	}

	@Inject(method = "pickUpItem", at = @At("HEAD"), cancellable = true)
	private void mite$reserveFoodOrRepairForEntityPhase(ServerLevel level, ItemEntity item, CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		var stack = item.getItem();
		// og:430-436/470-474: a skull has a head slot (1033-1036), but is
		// neither armor nor the ordinary pumpkin and cannot enter equipment pickup.
		if (stack.getItem() instanceof net.minecraft.world.item.BlockItem block
				&& block.getBlock() instanceof net.minecraft.world.level.block.AbstractSkullBlock) {
			ci.cancel();
			return;
		}

		// R196 og.tryPickUpItems:470-473 never equips meat, bones or snowballs.
		// On the piglin gold path, tools and armor may still qualify as equipment;
		// gold miscellany must reach the valuable phase (which rejects subtype 1 apples).
		if (MiteFoodOrRepairPickup.isFoodOrRepairItem(self, stack)
				|| (self instanceof net.minecraft.world.entity.monster.zombie.ZombifiedPiglin
						&& com.mite.content.MitePlayerMaterialLookup.hasR196Material(stack, "gold")
						&& com.mite.content.MiteToolStats.of(stack) == null
						&& !com.mite.content.W07R196ArmorIdentity.isArmor(stack))) {
			ci.cancel();
		}
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void mite$foodOrRepairPickup(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		if (!(self.level() instanceof ServerLevel level) || self.isRemoved() || !(self.getHealth() > 0.0F)) {
			return;
		}

		// og:624-626: sitting affects food seeking, but is not a physical pickup gate.
		boolean refrainsFromEating = self instanceof TamableAnimal tame && tame.isTame()
				&& self.getHealth() / self.getMaxHealth() > 0.5F;
		// og:628-631: decrementing 1 to 0 still skips this entire pickup phase.
		if (this.mite$foodOrRepairPickupCooldown.tickAndIsBlocked()) {
			return;
		}

		// og.getBoundingBoxForItemPickup:439-445; independent of canPickUpLoot and mobGriefing.
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class,
				self.getBoundingBox().inflate(1.0, 0.25, 1.0))) {
			if (!MiteFoodOrRepairPickup.canPickUp(level, self, item)) {
				continue;
			}
			if (MiteFoodOrRepairPickup.tryPickUp(self, item, refrainsFromEating)) {
				break;
			}
			// og.c():645-666：willPickupAsValuable 分支（og:1330 默认 false；tn:204-206 金物）。
			// 末影人（tg:123）由 EndermanMixin 自有路径承载，这里只接僵尸猪人。
			if (self instanceof net.minecraft.world.entity.monster.zombie.ZombifiedPiglin
					&& com.mite.content.MiteZombifiedPiglinLegacyAiGoal.willPickupAsValuable(item.getItem())) {
				com.mite.content.MiteArrowRecovery.addContainedItem(self, item.getItem());
				this.mite$setRepairPickupCooldown(40);
				com.mite.content.MiteItemPickup.tail(self, item);
				((com.mite.content.MiteDespawnCounter) self).mite$refreshDespawnCounter(-2400);
				break;
			}
		}
	}
}
