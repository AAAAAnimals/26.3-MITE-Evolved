package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 世界创建时刻（天气种子源）同步包（服务端 → 客户端）。
 *
 * <p>对应 R196 登录包 {@code ep.world_creation_time}（{@code hn:66-84} 构造 → {@code bcw:140-151} 客户端世界构造）
 * 与重生包 {@code Packet9Respawn.world_creation_time}（{@code bcw:848}）。R196 两端据此以
 * {@code getWorldCreationTime() + 维度 id × 938473 + day} 生成**同源**天气事件（{@code abw.generateWeatherEvents:6356}）。
 *
 * <p>用于 A09：端口原对非 {@code ServerLevel} 一律以 seed 0 计算（{@code MiteWeather.mite$seed}）⇒ 客户端
 * 醒来重算（{@code bcw:1298-1301}）与服务端事件不同源。
 */
public record MiteWorldClockPayload(long worldCreationTime, long hashedSeed) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteWorldClockPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "world_clock"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteWorldClockPayload> CODEC =
			CustomPacketPayload.codec(MiteWorldClockPayload::write, MiteWorldClockPayload::new);

	private MiteWorldClockPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readLong(), buf.readLong());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeLong(this.worldCreationTime);
		buf.writeLong(this.hashedSeed);
	}

	@Override
	public CustomPacketPayload.Type<MiteWorldClockPayload> type() {
		return TYPE;
	}
}
