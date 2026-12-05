package com.mite.command;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** aa:136-138/201-203/283-285, bcw:1427-1429/1472-1474/1488-1492. */
public record W01CommandSignalPayload(int signal, double x, double y, double z) implements CustomPacketPayload {
	public static final int SYNC_POS = 0;
	public static final int TOGGLE_MUTE = 1;
	public static final int LIST_COMMANDS = 2;
	public static final Type<W01CommandSignalPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("mite", "w01_command_signal"));
	public static final StreamCodec<RegistryFriendlyByteBuf, W01CommandSignalPayload> CODEC =
			CustomPacketPayload.codec(W01CommandSignalPayload::write, W01CommandSignalPayload::new);
	private W01CommandSignalPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readByte(), buf.readDouble(), buf.readDouble(), buf.readDouble());
	}
	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeByte(signal);
		buf.writeDouble(x);
		buf.writeDouble(y);
		buf.writeDouble(z);
	}
	@Override public Type<W01CommandSignalPayload> type() { return TYPE; }
}
