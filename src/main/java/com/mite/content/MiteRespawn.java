package com.mite.content;

import java.util.List;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * R196 玩家死亡自动重生倒计时（{@code MITEConstant.seconds_to_auto_respawn = 120}）。
 *
 * <ul>
 *   <li>{@code jv.onDeath ... :922}：死亡时 {@code respawn_countdown = 120}（单位：**秒**）；</li>
 *   <li>{@code jv.updateRespawnCountdown:448-452}：{@code respawn_countdown > 0 && world.getTotalWorldTime() % 20 == 0}
 *       → 每秒 −1（由 {@code js:1103-1107} 在非「全睡眠」时驱动）；</li>
 *   <li>{@code jv:193-196/258}：倒计时**持久化**于玩家 NBT（键 {@code respawn_countdown}，缺省 120）；</li>
 *   <li>{@code avc:18-20,38-42,62-68,77-87}：两个普通模式按钮始终可见，前 20 客户端刻禁用；
 *       倒计时到 0 调用与手动点击相同的重生动作。</li>
 *   <li>{@code ka:554-560}：普通模式仅在 {@code health <= 0} 时执行重生。</li>
 * </ul>
 *
 * <p><b>登记（差异）</b>：
 * <ul>
 *   <li>无倒计时附件的旧存档在首次同步已死亡玩家时补 canonical 缺省值 120。</li>
 *   <li>R196 的 {@code allPlayersAsleepOrDead} 含 tournament 分支（{@code !isZevimrgvInTournament}），端口无对应态，略。</li>
 * </ul>
 */
public final class MiteRespawn {
	/** R196 {@code MITEConstant.seconds_to_auto_respawn:38}。 */
	public static final int SECONDS_TO_AUTO_RESPAWN = 120;

	private MiteRespawn() {
	}

	/** R196 {@code jv:922}：死亡时把倒计时重置为 120 秒（写入持久附件）。 */
	public static void schedule(ServerPlayer player) {
		player.setAttached(MiteAttachments.RESPAWN_COUNTDOWN, SECONDS_TO_AUTO_RESPAWN);
	}

	/** R196 js:1103-1107 and jv:448-452: countdown follows each dimension's own clock and sleepers. */
	public static void tick(MinecraftServer server) {
		// Host ServerLevel drops a dead player from level.players() after tickDeath removes the entity
		// (R196 keeps it in world.playerEntities until respawn), so walk the server list and use each
		// player's own dimension. Dead players are skipped by allPlayersAsleepOrDead either way.
		var decrementByLevel = new java.util.IdentityHashMap<net.minecraft.server.level.ServerLevel, Boolean>();
		for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
			var level = player.level();
			boolean decrement = decrementByLevel.computeIfAbsent(level, l -> l.tickRateManager().runsNormally()
					&& l.getGameTime() % 20L == 0L && !allPlayersAsleepOrDead(l.players()));
			Integer countdown = player.getAttached(MiteAttachments.RESPAWN_COUNTDOWN);
			if (decrement && countdown != null && countdown > 0) {
				countdown--;
				player.setAttached(MiteAttachments.RESPAWN_COUNTDOWN, countdown);
			}
			// R196 ka:1131-1132 answers even while the countdown is paused or already zero.
			if (player.isDeadOrDying()) {
				short value = (short) (countdown == null ? SECONDS_TO_AUTO_RESPAWN : Math.max(countdown, 0));
				if (countdown == null) player.setAttached(MiteAttachments.RESPAWN_COUNTDOWN, (int) value);
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
						new MiteRespawnCountdownPayload(value));
			}
		}
	}

	private static boolean allPlayersAsleepOrDead(List<ServerPlayer> players) {
		boolean atLeastOneAliveAndAsleep = false;

		for (ServerPlayer player : players) {
			if (player.isSpectator() || player.isDeadOrDying()) {
				continue;
			}

			if (!player.isSleeping()) {
				return false;
			}

			atLeastOneAliveAndAsleep = true;
		}

		return atLeastOneAliveAndAsleep;
	}
}
