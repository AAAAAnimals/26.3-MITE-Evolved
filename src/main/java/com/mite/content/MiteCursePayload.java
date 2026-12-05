package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Distinct Packet85 curse signals; learned FX is an independent tracking-entity event. */
public record MiteCursePayload(int event, int curseId, boolean known, int entityId) implements CustomPacketPayload {
	public static final int CURSED = 0, REALIZED = 1, LEARNED = 2, LIFTED = 3, LEARNED_FX = 4;
	public static final CustomPacketPayload.Type<MiteCursePayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "curse"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MiteCursePayload> CODEC =
			CustomPacketPayload.codec(MiteCursePayload::write, MiteCursePayload::new);

	/** Keeps the previous Java call contract valid; all actual producers now choose an explicit signal. */
	public MiteCursePayload(int curseId, boolean known) { this(curseId > 0 ? REALIZED : LIFTED, curseId, known, 0); }
	public MiteCursePayload(int event, int curseId) { this(event, curseId, false, 0); }
	private MiteCursePayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt());
	}
	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(event); buf.writeVarInt(curseId); buf.writeBoolean(known); buf.writeVarInt(entityId);
	}
	@Override public CustomPacketPayload.Type<MiteCursePayload> type() { return TYPE; }
}
