package com.mite.client;

import com.mite.content.MiteCraftingTier;
import com.mite.content.MiteW10CraftingSignalPayload;
import com.mite.content.MiteW10CraftingSlotState;
import com.mite.content.MiteW10CraftingTake;
import com.mite.food.MiteFoodData;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.AbstractCraftingMenu;

/** MITEContainerCrafting:93-108, followed by uy:576-584 at the same Player.tick HEAD phase. */
public final class MiteW10CraftingClientProtocol {
    private static boolean enabled;

    private MiteW10CraftingClientProtocol() { }

    /** Install only with the real recipe provider and removal of the old server maturation path. */
    public static void activateAfterAtomicCutover() { enabled = true; }

    public static void tick(AbstractCraftingMenu menu, LocalPlayer player) {
        if (!enabled) {
            // uy:576-584: slot unlock is independent of crafting completion cutover.
            MiteW10CraftingSlotState.onUpdate(menu, ClientPlayNetworking::send);
            return;
        }
        MiteCraftingTier tier = (MiteCraftingTier) menu;
        if (tier.mite$isCraftingProceed() && player.getFoodData() instanceof MiteFoodData food
                && food.mite$stats().hasFoodEnergy()) {
            int ticks = tier.mite$getCraftingTicks() + 1;
            tier.mite$setCraftingTicks(ticks);
            if (ticks >= tier.mite$getCraftingPeriod()) {
                var output = menu.getSlot(0).getItem();
                int cost = tier.mite$getCraftingExperienceCost();
                MiteW10CraftingSlotState.recordSizes(menu);
                // F-0157：扣减只由服务端做一次（MiteW10CraftingSignalPayload.receive 的 COMPLETED 支
                // → MiteW10CraftingTake.take + giveExperiencePoints）。此处原先也调了一次 take(...)，
                // 与收包端构成双事务（产物被扣两次）；客户端现在只发意图，不再本地扣减
                // （canonical MITEContainerCrafting:93-108 的扣减在服务端容器逻辑里）。
                ClientPlayNetworking.send(new MiteW10CraftingSignalPayload(MiteW10CraftingSignalPayload.COMPLETED, cost));
                MiteW10CraftingSlotState.lockChanged(menu);
                if (cost > 0) tier.mite$setCraftingProceed(false);
                tier.mite$setCraftingTicks(0);
            }
        }
        MiteW10CraftingSlotState.onUpdate(menu, ClientPlayNetworking::send);
    }

    public static void receive(MiteW10CraftingSignalPayload payload, LocalPlayer player) {
        if (payload.signal() == MiteW10CraftingSignalPayload.UNLOCK_SLOTS && player != null) {
            MiteW10CraftingSlotState.unlockNextTick(player.containerMenu);
        }
    }
}
