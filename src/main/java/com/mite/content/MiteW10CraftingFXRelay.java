package com.mite.content;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** ka.handleBroadcastToAssociatedPlayers:1180-1187, Packet90 include_sender=false. */
public final class MiteW10CraftingFXRelay {
    private MiteW10CraftingFXRelay() { }

    /** Reuses the same FX payload in both directions; do not reroll, craft, or validate items here. */
    public static void relay(ServerPlayer sender, MiteCraftingFXPayload payload) {
        for (ServerPlayer associated : PlayerLookup.tracking(sender)) {
            if (associated != sender) ServerPlayNetworking.send(associated, payload);
        }
    }
}
