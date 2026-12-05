package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * 爆炸音高的 R196 通道：服务端在 finalize 时用**世界 RNG** 抽两次 {@code nextFloat} 算出 pitch，
 * 随包下发给客户端，客户端直接使用该值而**不再自己抽随机**。
 *
 * <p>canonical 证据：
 * <ul>
 *   <li>{@code reference/MITE-R196-verified-src/abr.java:213-215} ——
 *       {@code this.k.a(x, y, z, "random.explode", 4.0F,
 *        (1.0F + (k.s.nextFloat() - k.s.nextFloat()) * 0.2F) * 0.7F)}：
 *       音量 4.0F 固定，音高 = 两次世界 {@code nextFloat} 之差，各 0.2 权重，再乘 0.7；
 *       该调用位于 {@code a(boolean)} 的**开头**（先音效，后粒子/逐块结算）。</li>
 *   <li>{@code reference/MITE-R196-verified-src/abr.java:12} —— 生火用私有 Random，说明世界 RNG 的
 *       爆炸消费点只有「每射线一次」与「音效两次」。</li>
 * </ul>
 *
 * <p>现代为什么必须新增通道（{@code reference/mc-26.3-src}）：
 * <ul>
 *   <li>{@code ClientboundExplodePacket}（55 行 record）字段只有
 *       {@code center/radius/blockCount/playerKnockback/explosionParticle/explosionSound/blockParticles/playSound}
 *       —— <b>没有 pitch</b>。</li>
 *   <li>{@code ClientPacketListener.handleExplosion:1341-1352} 在客户端用
 *       {@code level.getRandom().nextFloat()} 抽两次现算 pitch
 *       ⇒ 服务端 canonical 的两次世界 RNG 消费在端口里被搬到了客户端（世界/客户端两条流各自错位）。</li>
 * </ul>
 *
 * <p><b>时序保证</b>：本包在 {@code ServerExplosion.explode()} 内（{@code interactWithBlocks} 入口）发送，
 * 而 {@code ClientboundExplodePacket} 是在 {@code ServerLevel.explode} 里 {@code explode()} 返回**之后**才构造并广播
 * ⇒ 同一连接上本包必然先于爆炸包到达，客户端读到 pending 值后再处理爆炸包。
 *
 * <p><b>注册待主窗</b>（{@code MiteMod.java} 主窗独占）：
 * <pre>
 * net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
 *     .register(com.mite.content.R196ExplosionPitchPayload.TYPE, com.mite.content.R196ExplosionPitchPayload.CODEC);
 * </pre>
 * 客户端接收器（{@code MiteModClient.java} 主窗独占）：
 * <pre>
 * net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
 *     com.mite.content.R196ExplosionPitchPayload.TYPE,
 *     (payload, context) -> com.mite.content.R196ExplosionPitchPayload.accept(payload));
 * </pre>
 * 参考同构先例：{@code MiteFishingSoundPayload}（record + TYPE + CODEC + 静态 send + canSend 守卫）。
 */
public record R196ExplosionPitchPayload(double x, double y, double z, float pitch) implements CustomPacketPayload {

	public static final Type<R196ExplosionPitchPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath("mite", "r196_explosion_pitch"));

	public static final StreamCodec<RegistryFriendlyByteBuf, R196ExplosionPitchPayload> CODEC =
			CustomPacketPayload.codec(R196ExplosionPitchPayload::write, R196ExplosionPitchPayload::new);

	private R196ExplosionPitchPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeDouble(x);
		buf.writeDouble(y);
		buf.writeDouble(z);
		buf.writeFloat(pitch);
	}

	@Override
	public Type<R196ExplosionPitchPayload> type() {
		return TYPE;
	}

	/**
	 * abr.java:213-215 的音高式：{@code (1.0F + (nextFloat() - nextFloat()) * 0.2F) * 0.7F}。
	 * 调用方必须传入**世界 RandomSource**（服务端 {@code level.getRandom()}），两次抽取顺序不可颠倒。
	 */
	public static float r196Pitch(RandomSource random) {
		return (1.0F + (random.nextFloat() - random.nextFloat()) * 0.2F) * 0.7F;
	}

	/**
	 * 与 {@code ServerLevel.explode} 广播爆炸包的收件人集合完全一致：
	 * {@code reference/mc-26.3-src/net/minecraft/server/level/ServerLevel.java:1243}
	 * {@code player.distanceToSqr(center) < 4096.0}（注意是平方距离，即 <64 格）。
	 */
	public static void send(ServerLevel level, Vec3 center, float pitch) {
		R196ExplosionPitchPayload payload = new R196ExplosionPitchPayload(center.x, center.y, center.z, pitch);
		for (var player : level.players()) {
			if (player.distanceToSqr(center) < 4096.0
					&& net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(player, TYPE)) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
			}
		}
	}

	// ---------------- 客户端 pending 槽（客户端线程内消费，故 volatile 足够） ----------------

	private static volatile float pendingPitch = Float.NaN;
	private static volatile double pendingX;
	private static volatile double pendingY;
	private static volatile double pendingZ;

	/** 客户端接收器调用：暂存本 tick 爆炸的服务端音高。 */
	public static void accept(R196ExplosionPitchPayload payload) {
		pendingPitch = payload.pitch;
		pendingX = payload.x;
		pendingY = payload.y;
		pendingZ = payload.z;
	}

	/**
	 * 客户端 {@code handleExplosion} 取用：中心坐标需与 pending 完全一致（同一连接上先到的那个包），
	 * 取用后立即清空；不匹配返回 {@code NaN}（调用方回退到现代算法）。
	 */
	public static float takePendingPitch(double x, double y, double z) {
		float stored = pendingPitch;
		if (Float.isNaN(stored)) return Float.NaN;
		if (pendingX != x || pendingY != y || pendingZ != z) return Float.NaN;
		pendingPitch = Float.NaN;
		return stored;
	}
}
