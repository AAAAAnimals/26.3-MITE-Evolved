package com.mite.content;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.ResultSlot;

/** ka:919-925,1076-1077 / bcw:1294-1295; no cost validation or anti-cheat is added. */
public record MiteW10CraftingSignalPayload(int signal, int value) implements CustomPacketPayload {
    public static final int COMPLETED = 0;
    public static final int SLOT_LOCKED = 1;
    public static final int UNLOCK_SLOTS = 2;
    public static final Type<MiteW10CraftingSignalPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("mite", "w10_crafting_signal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MiteW10CraftingSignalPayload> CODEC =
            CustomPacketPayload.codec(MiteW10CraftingSignalPayload::write, MiteW10CraftingSignalPayload::new);

    private MiteW10CraftingSignalPayload(RegistryFriendlyByteBuf buffer) {
        this(buffer.readUnsignedByte(), buffer.readInt());
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeByte(signal);
        buffer.writeInt(value);
    }

    public static void receive(ServerPlayer player, MiteW10CraftingSignalPayload payload) {
        if (payload.signal == COMPLETED) {
            if (player.containerMenu instanceof AbstractCraftingMenu menu
                    && menu.getSlot(0) instanceof ResultSlot && menu instanceof MiteCraftingTier tier) {
                MiteW10CraftingTake.take(menu, player, menu.getSlot(0).getItem(), tier.mite$getCraftingConsumption());
                player.giveExperiencePoints(-payload.value);
            }
        } else if (payload.signal == SLOT_LOCKED) {
            sendUnlock(player);
        }
    }

    public static void sendUnlock(ServerPlayer player) {
        ServerPlayNetworking.send(player, new MiteW10CraftingSignalPayload(UNLOCK_SLOTS, 0));
    }

    @Override public Type<MiteW10CraftingSignalPayload> type() { return TYPE; }
}
