package com.mite.mixin;

import java.util.List;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 vf.b:32-46 observer transition, after ordinary slot synchronization.
 * The per-menu cache is independent of DataSlot.prevValue and full-state sync.
 * Only server menus backed by a real brewing stand enter this bounded adapter.
 * Sound delivery, initialization packets and extra modern data remain PARTIAL.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class R196BrewingBoilMixin {
	@Shadow @Final private List<ContainerListener> containerListeners;
	@Unique private int mite$oldBrew;

	@Unique
	private BrewingStandBlockEntity mite$observedBrewingStand() {
		AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
		if (!(self instanceof BrewingStandMenu) || self.slots.isEmpty()
				|| !(self.slots.get(0).container instanceof BrewingStandBlockEntity stand)
				|| !(stand.getLevel() instanceof ServerLevel)) {
			return null;
		}
		return stand;
	}

	@Inject(method = "broadcastChanges()V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;synchronizeCarriedToRemote()V",
			shift = At.Shift.AFTER), require = 1, allow = 1)
	private void mite$r196BoilObservers(CallbackInfo ci) {
		BrewingStandBlockEntity stand = mite$observedBrewingStand();
		if (stand == null) return;
		BrewingStandMenu menu = (BrewingStandMenu) (Object) this;
		ServerLevel level = (ServerLevel) stand.getLevel();
		BlockPos pos = stand.getBlockPos();
		for (int i = 0; i < this.containerListeners.size(); i++) {
			ContainerListener listener = this.containerListeners.get(i);
			if (this.mite$oldBrew != menu.getBrewingTicks()) {
				listener.dataChanged(menu, 0, menu.getBrewingTicks());
				if (this.mite$oldBrew == 0) {
					level.playSound(null, (double) (pos.getX() + 0.5F), (double) (pos.getY() + 0.5F), (double) (pos.getZ() + 0.5F),
							MiteSounds.RANDOM_BOIL, SoundSource.BLOCKS, 0.2F,
							0.9F + (level.getRandom().nextFloat() + level.getRandom().nextFloat()) / 10.0F);
				}
			}
		}
		this.mite$oldBrew = menu.getBrewingTicks();
	}

	@WrapOperation(method = "broadcastChanges()V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;updateDataSlotListeners(II)V"),
			require = 1, allow = 1)
	private void mite$r196BrewDataNotification(AbstractContainerMenu menu, int id, int value,
			Operation<Void> original) {
		if (id == 0 && mite$observedBrewingStand() != null) return;
		original.call(menu, id, value);
	}
}
