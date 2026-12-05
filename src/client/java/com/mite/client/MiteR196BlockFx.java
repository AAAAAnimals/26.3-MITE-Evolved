package com.mite.client;

import com.mite.content.MiteR196BlockFxClientFX;
import com.mite.content.MiteR196BlockFxPayload;
import com.mite.mixin.client.R196ClientPacketRandomAccessor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;

/**
 * Installs the canonical {@code EnumBlockFX} sink against the live connection
 * ({@code bcw.handleBlockFX:1675-1758}).
 *
 * <p>粒子/音效构造与 W10 雪球共用 {@link MiteW10SnowballFX}（R196 atlas、生命周期、剔除门只有一份实现）。
 */
public final class MiteR196BlockFx {
	private MiteR196BlockFx() {
	}

	public static void receive(MiteR196BlockFxPayload payload, ClientLevel level, ClientPacketListener connection) {
		if (level == null || connection == null) {
			return;
		}
		var packetRandom = ((R196ClientPacketRandomAccessor) connection).mite$packetRandom();
		MiteR196BlockFxClientFX.Sink sink = new MiteR196BlockFxClientFX.Sink() {
			@Override
			public void particle(String name, double x, double y, double z, double dx, double dy, double dz) {
				MiteW10SnowballFX.canonicalParticle(level, name, x, y, z, dx, dy, dz);
			}

			@Override
			public void fizz(double x, double y, double z, float volume, float pitch) {
				MiteW10SnowballFX.fizz(level, x, y, z, volume, pitch);
			}
		};
		MiteR196BlockFxClientFX.receive(payload.kind(), payload.x(), payload.y(), payload.z(), sink, packetRandom);
	}
}