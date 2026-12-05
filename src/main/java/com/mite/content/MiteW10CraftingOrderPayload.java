package com.mite.content;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Order carrier for F-0154: one packet per slot of the R196 crafting-table visible order.
 *
 * <p>The order itself is not sent; both sides read the shared table in {@link MiteW10CraftingOrder}
 * (canonical {@code aaf.java:8} insertion order, {@code aaf.java:15-26} twelve insertion points,
 * {@code aaf.java:448-476} material-major tables, {@code aaf.java:27-522} inline line order).
 * This packet only says "slot {@code index} of {@code total} exists", so a slot whose recipe has no
 * verified port id is simply never announced and therefore never takes an index.
 *
 * <p>No cost validation and no anti-cheat is added; this is a display-order carrier only.
 */
public record MiteW10CraftingOrderPayload(int index, int total) implements CustomPacketPayload {

    public static final Type<MiteW10CraftingOrderPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("mite", "r196_crafting_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MiteW10CraftingOrderPayload> CODEC =
            CustomPacketPayload.codec(MiteW10CraftingOrderPayload::write, MiteW10CraftingOrderPayload::new);

    private static final Logger LOGGER = LoggerFactory.getLogger("mite-crafting-order");

    private MiteW10CraftingOrderPayload(RegistryFriendlyByteBuf buffer) {
        this(buffer.readInt(), buffer.readInt());
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeInt(index);
        buffer.writeInt(total);
    }

    /** Sends one slot announcement to {@code player}; silently skipped when the client cannot receive it. */
    public static void send(ServerPlayer player, int index, int total) {
        if (!ServerPlayNetworking.canSend(player, TYPE)) {
            return;
        }
        ServerPlayNetworking.send(player, new MiteW10CraftingOrderPayload(index, total));
    }

    /** Sends the whole order, one packet per slot, in ascending slot order. */
    public static void sendAll(ServerPlayer player) {
        int total = MiteW10CraftingOrder.total();
        for (int index = 0; index < total; index++) {
            send(player, index, total);
        }
        LOGGER.info("order sent n={} gaps={} skipped={} verified={}", total,
                MiteW10CraftingOrder.knownGaps(), MiteW10CraftingOrder.skippedUnmapped(),
                MiteW10CraftingOrder.verifyOrder());
    }

    /** Client side: records the announced slot. Runs on the network thread, touches no client-only class. */
    public static void accept(MiteW10CraftingOrderPayload payload) {
        MiteW10CraftingOrder.acceptOrderPacket(payload.index, payload.total);
    }

    @Override public Type<MiteW10CraftingOrderPayload> type() { return TYPE; }
}
