package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * R196 {@code Packet80LongDistanceSound}（`jo.java:36-39` 服务端发送 / `bln.java:342-350` 客户端接收）在端口的适配。
 *
 * <p>R196 语义：服务端只发给「**同维度**、距该实体 **< 64 格**、且**自身露天**（`hn:681-693` 的
 * `var13.isOutdoors()`）」的玩家；客户端收到后**再按 `16.0 <= 距离 <= 64.0`** 才播放
 * （`bln:342-353`：`min_distance = 16.0F`、`max_distance = 64.0F`，超出即 return）。
 * 事件名为字符串（R196 同形：`bln:347 this.d.b(par1Str)` 按名取音效记录）；端口用完整 id 字符串
 * （如 {@code "mite:mob.wolf.howl"}）在客户端还原为 {@code SoundEvent}。
 */
public record MiteLongDistanceSoundPayload(String sound, float x, float y, float z, float volume, float pitch)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteLongDistanceSoundPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "long_distance_sound"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MiteLongDistanceSoundPayload> CODEC =
			CustomPacketPayload.codec(MiteLongDistanceSoundPayload::write, MiteLongDistanceSoundPayload::new);

	private MiteLongDistanceSoundPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readUtf(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeUtf(this.sound);
		buf.writeFloat(this.x);
		buf.writeFloat(this.y);
		buf.writeFloat(this.z);
		buf.writeFloat(this.volume);
		buf.writeFloat(this.pitch);
	}

	@Override
	public CustomPacketPayload.Type<MiteLongDistanceSoundPayload> type() {
		return TYPE;
	}
}
