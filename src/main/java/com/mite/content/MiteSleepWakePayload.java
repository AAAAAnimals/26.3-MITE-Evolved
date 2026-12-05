package com.mite.content;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** jv:1071 / dj:17-20 carries both the waking player and the entity to look at. */
public record MiteSleepWakePayload(int playerId, int causeId, BlockPos bed) implements CustomPacketPayload {
	public static final Type<MiteSleepWakePayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath("mite", "sleep_wake"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MiteSleepWakePayload> CODEC =
			CustomPacketPayload.codec(MiteSleepWakePayload::write, MiteSleepWakePayload::new);
	private static final ThreadLocal<Entity> WAKE_CAUSE = new ThreadLocal<>();

	private MiteSleepWakePayload(RegistryFriendlyByteBuf buf) {
		this(buf.readInt(), buf.readInt(), buf.readBlockPos());
	}
	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeInt(playerId);
		buf.writeInt(causeId);
		buf.writeBlockPos(bed);
	}
	@Override public Type<MiteSleepWakePayload> type() { return TYPE; }

	/** The target is scoped to this synchronous wake only; removed even if the host throws. */
	public static void wake(ServerPlayer player, Entity cause) {
		Entity previous = WAKE_CAUSE.get();
		WAKE_CAUSE.set(cause);
		try { player.stopSleepInBed(true, true); }
		finally { if (previous == null) WAKE_CAUSE.remove(); else WAKE_CAUSE.set(previous); }
	}
	public static Entity currentCause() { return WAKE_CAUSE.get(); }

	/** Called after the host clears the bed and before ServerPlayer sends its position/rotation. */
	public static void finishServerWake(ServerPlayer player, Entity cause, BlockPos bed) {
		rotate(player, cause, bed);
		MiteSleepWakePayload payload = new MiteSleepWakePayload(player.getId(), cause == null ? -1 : cause.getId(), bed);
		for (ServerPlayer observer : PlayerLookup.tracking(player)) ServerPlayNetworking.send(observer, payload);
		ServerPlayNetworking.send(player, payload);
	}

	/** Apply after clearing the bed, so the host's default bed-facing rotation cannot overwrite it. */
	public void applyClient(Level level) {
		if (!(level.getEntity(playerId) instanceof Player player)) return;
		if (player.getSleepingPos().isPresent()) player.stopSleeping();
		Entity cause = causeId == -1 ? null : level.getEntity(causeId);
		rotate(player, cause, bed);
		// uf:1505-1508 synchronizes previous position on the client, not previous rotation.
		player.xOld = player.xo = player.getX();
		player.yOld = player.yo = player.getY();
		player.zOld = player.zo = player.getZ();
	}

	/** uf:1491-1500; of:2559-2560,2636-2638; pe:66-75 (including float sqrt before widening). */
	private static void rotate(Player player, Entity cause, BlockPos bed) {
		Vec3 target = cause == null ? Vec3.atCenterOf(bed)
				: cause instanceof LivingEntity ? new Vec3(cause.getX(), cause.getBoundingBox().minY + cause.getBbHeight() * 0.75F, cause.getZ())
				: cause.getBoundingBox().getCenter();
		Vec3 eye = player.getEyePosition();
		double dx = target.x - eye.x, dz = target.z - eye.z;
		double horizontal = (float) Math.sqrt(dx * dx + dz * dz);
		player.setYRot((float) (Math.atan2(eye.x - target.x, target.z - eye.z) * 180.0 / Math.PI));
		player.setXRot((float) (-(Math.atan2(target.y - eye.y, horizontal) * 180.0 / Math.PI)));
	}
}
