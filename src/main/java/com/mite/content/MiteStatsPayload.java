package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * MITE 生存状态的服务端 → 客户端同步包（F08）。
 *
 * <p>对应 R196 {@code jv.java:606-614} 向客户端同步营养不良位、胰岛素等级/值；
 * 这里额外带上饱食/营养/三类营养，供 MITE 状态栏显示服务端权威数据。
 */
public record MiteStatsPayload(int satiation, int nutrition, float hunger, int protein,
		int essentialFats, int phytonutrients, int insulin, boolean malnourished, int skills, float visionDimming,
		int nutritionLimit)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteStatsPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "stats"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteStatsPayload> CODEC =
			CustomPacketPayload.codec(MiteStatsPayload::write, MiteStatsPayload::new);

	private MiteStatsPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readVarInt(),
				buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(),
				buf.readFloat(), buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.satiation);
		buf.writeVarInt(this.nutrition);
		buf.writeFloat(this.hunger);
		buf.writeVarInt(this.protein);
		buf.writeVarInt(this.essentialFats);
		buf.writeVarInt(this.phytonutrients);
		buf.writeVarInt(this.insulin);
		buf.writeBoolean(this.malnourished);
		buf.writeVarInt(this.skills); // R196 jv:1470 Packet85 skillset
		buf.writeFloat(this.visionDimming); // R196 Packet8UpdateHealth.vision_dimming
		buf.writeVarInt(this.nutritionLimit);
	}

	@Override
	public CustomPacketPayload.Type<MiteStatsPayload> type() {
		return TYPE;
	}
}
