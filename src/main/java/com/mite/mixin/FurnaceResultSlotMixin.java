package com.mite.mixin;

import com.mite.content.MiteFurnaceHeat;
import com.mite.content.MiteSmelting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** vq.b + SlotCraftingBase.b：只按本次实际取出数量奖励，不使用现代累积配方经验。 */
@Mixin(FurnaceResultSlot.class)
public class FurnaceResultSlotMixin {
	@Shadow @Final private Player player;
	@Shadow private int removeCount;

	@Inject(method = "checkTakeAchievements", at = @At("HEAD"), cancellable = true)
	private void mite$rewardOutput(ItemStack carried, CallbackInfo ci) {
		Slot slot = (Slot) (Object) this;
		if (!(slot.container instanceof BlockEntity entity)
				|| MiteFurnaceHeat.furnaceMaxHeat(entity.getBlockState().getBlock()) <= 0) return;
		if (this.player instanceof ServerPlayer serverPlayer) {
			int xp = MiteSmelting.experienceReward(carried, this.removeCount);
			if (xp > 0) serverPlayer.level().addFreshEntity(new ExperienceOrb(serverPlayer.level(),
					this.player.getX(), this.player.getY() + 0.5, this.player.getZ() + 0.5, xp));
		}
		carried.onCraftedBy(this.player, this.removeCount);
		this.removeCount = 0;
		// canonical vq.b:21-33：熔炼产物取走 → 按产物授予（工单 #38）。
		if (this.player instanceof ServerPlayer serverPlayer) {
			com.mite.content.MiteAchievementGrant.onSmelt(serverPlayer, carried);
		}
		ci.cancel();
	}
}
