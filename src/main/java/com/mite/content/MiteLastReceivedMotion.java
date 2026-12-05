package com.mite.content;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * AI-M15：canonical {@code jv.last_received_motion_x/z}（EntityPlayerMP 字段），由
 * {@code ka.java:102-111}（NetServerHandler.handleFlying）在应用位置**之前**写入：
 * <pre>
 * ew(PosLook) 且 b==-999 &amp;&amp; d==-999（载具）→ motion = packet.a / packet.c
 * 非 ev(Pos) 非 ew(PosLook)                 → motion = 0
 * 否则                                       → motion = packet.a - u / packet.c - w
 * </pre>
 * 26.3 的载具移动走独立包（ServerboundMoveVehiclePacket），ServerboundMovePlayerPacket 不再有 -999 哨兵 ⇒ 首支不可达。
 * 读取：canonical {@code nn.java:3100-3121} getPredictedPosX/Z（|motion|&lt;=1 才用，否则回落 x/z 速度）。
 */
public final class MiteLastReceivedMotion {
	private static final Map<ServerPlayer, double[]> MOTION = new WeakHashMap<>();

	private MiteLastReceivedMotion() {
	}

	public static synchronized void set(ServerPlayer player, double x, double z) {
		MOTION.put(player, new double[] {x, z});
	}

	private static synchronized double[] get(ServerPlayer player) {
		double[] m = MOTION.get(player);
		return m != null ? m : new double[] {0.0, 0.0};
	}

	/** canonical nn.java:3100-3109。 */
	public static double predictedPosX(Entity entity, float lead) {
		if (entity instanceof ServerPlayer player) {
			double mx = get(player)[0];
			if (Math.abs(mx) <= 1.0) {
				return entity.getX() + mx * lead;
			}
		}
		return entity.getX() + entity.getDeltaMovement().x * lead;
	}

	/** canonical nn.java:3111-3121。 */
	public static double predictedPosZ(Entity entity, float lead) {
		if (entity instanceof ServerPlayer player) {
			double mz = get(player)[1];
			if (Math.abs(mz) <= 1.0) {
				return entity.getZ() + mz * lead;
			}
		}
		return entity.getZ() + entity.getDeltaMovement().z * lead;
	}
}
