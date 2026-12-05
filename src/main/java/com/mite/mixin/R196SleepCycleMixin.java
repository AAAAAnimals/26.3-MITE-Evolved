package com.mite.mixin;

import com.mite.content.MiteConsciousState;
import com.mite.content.MiteConsciousStateHolder;
import com.mite.content.MiteMoon;
import com.mite.content.MiteSleepFastForward;
import com.mite.content.MiteSleepSignalPayload;

import java.util.function.BooleanSupplier;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #41 余项：**世界级睡眠循环**（canonical {@code js:183-199}）——把「该玩家上床即入睡」改为
 * R196 的「**全体非幽灵玩家在床**」触发，并补上 **血月阻止睡眠**。
 *
 * <pre>
 * js:183  if (this.hasNonGhostPlayers()) {
 * js:184     boolean sleeping_prevented = this.isBloodMoon(false) || is.isTournament();   // #42 禁移植 ⇒ 仅血月
 * js:185     if (!sleeping_prevented
 * js:186        &amp;&amp; this.allPlayersInBedOrDead()
 * js:187        &amp;&amp; (getAdjustedTimeOfDay() &lt; getTimeOfSunrise()-1000 || &gt;= getTimeOfSleeping())) {
 * js:188        if (this.allPlayersAsleepOrDead()) { runSleepTicks / wakeAllPlayersGently }
 * js:195        else { this.signalAllPlayersToStartFallingAsleep(); }
 * js:198     } else { this.wakeAllPlayersGently(); }
 * </pre>
 *
 * <p>辅助：{@code js:688-706 allPlayersInBedOrDead}（跳过幽灵/死亡，任一在床）、
 * {@code js:718-736 allPlayersAsleepOrDead}、{@code js:113-121 signalAllPlayersToStartFallingAsleep}
 * （仅对 {@code waking_up}/{@code fully_awake} 者置 {@code falling_asleep} + 发信号）、
 * {@code js:708-716 wakeAllPlayersGently}（对 {@code falling_asleep}/{@code sleeping} 者唤醒）。
 *
 * <p>js:177-199 的检查阶段放在宿主天气更新之后、睡眠跳时/世界时钟/实体 tick 之前。
 * 既有 MC 字节码 #705 的 owner 是 ServerLevel；tick 中第一次调用偏移 68，
 * 见 reviews/offline-fix-20261026/W07/curse-hooks-bytecode.txt。该证据只核实调用锚点，
 * 不代表 Mixin 已加载或游戏验证通过。runSleepTicks 的内部 food/ambush 循环不重入 world tick，
 * 因而内部不另调 checkCurses；每次真正的世界 tick 均执行，不跨帧去重。
 * canonical 日钟仍由独立维度时钟接线承担，ghost 映射与现代床流程等完整差异另记 partial。
 */
@Mixin(ServerLevel.class)
public abstract class R196SleepCycleMixin {
	/** A-67: R196 has no vanilla sleep vote. js.java:183-199 is the only sleep gate, so the
	 * host's areEnoughSleeping vote must not wake players or move the clock. */
	@Redirect(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/players/SleepStatus;areEnoughSleeping(I)Z"))
	private boolean mite$r196NoVanillaSleepVote(net.minecraft.server.players.SleepStatus status, int percentage) {
		return false;
	}

	@Inject(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;getGameRules()Lnet/minecraft/world/level/gamerules/GameRules;",
			ordinal = 0))
	private void mite$r196SleepCycle(BooleanSupplier haveTime, CallbackInfo ci) {
		ServerLevel self = (ServerLevel) (Object) this;
		// js:177 precedes sleep in EVERY dimension. No frame/tick cache: every world tick checks once.
		com.mite.content.MiteCurses.checkLevel(self);

		if (!Level.OVERWORLD.equals(self.dimension())) {
			return;
		}

		boolean sleepingPrevented = MiteMoon.isBloodMoon(self.getOverworldClockTime()); // js:184（日钟 = canonical I()）
		boolean someoneInBed = false;
		boolean allInBed = true;

		for (ServerPlayer player : self.players()) {
			if (player.isSpectator()) {
				continue; // isGhost 近似
			}

			if (!player.isAlive()) {
				continue;
			}

			if (player.getSleepingPos().isEmpty()
					|| !(self.getBlockState(player.getSleepingPos().orElseThrow()).getBlock()
							instanceof net.minecraft.world.level.block.BedBlock)) {
				allInBed = false; // js:697 `if (!player.inBed()) return false;`（端口 inBed = sleepingPos 存在；
				//  **不能**用 isSleeping()：它被 MiteServerPlayerConsciousMixin 覆写为 conscious==SLEEPING，
				//  而 conscious 只能由客户端渐睡回报推进 ⇒ 用 isSleeping 会闭环死锁）
			}

			someoneInBed = true;
		}

		if (!someoneInBed) {
			return; // js:183 hasNonGhostPlayers()
		}

		if (!sleepingPrevented && allInBed && MiteSleepFastForward.inSleepWindow(self)) { // js:185-187
			boolean allAsleep = true;

			for (ServerPlayer player : self.players()) {
				if (player.isSpectator() || !player.isAlive()) {
					continue;
				}

				if (!player.isSleeping()) { // js:727-729（R196 isSleeping = conscious==sleeping；端口已覆写为该语义）
					allAsleep = false;
					break;
				}
			}

			if (allAsleep) {
				if (self.getServer().getGlobalGameRules().get(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME)) { // js:189-190
					MiteSleepFastForward.runSleepTicks(self, MiteSleepFastForward.timeTillSunrise(self));
				} else {
					mite$wakeAllPlayersGently(self); // js:191-193
				}
			} else {
				mite$signalAllPlayersToStartFallingAsleep(self); // js:195
			}
		} else {
			mite$wakeAllPlayersGently(self); // js:198（含血月阻止睡眠 / 非夜间窗）
		}
	}

	/** canonical {@code js:113-121} + {@code js:104-111}。 */
	private static void mite$signalAllPlayersToStartFallingAsleep(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue;
			}

			if (player instanceof MiteConsciousStateHolder holder) {
				MiteConsciousState state = holder.mite$getConsciousState();

				if (state == MiteConsciousState.WAKING_UP || state == MiteConsciousState.FULLY_AWAKE) {
					holder.mite$setConsciousState(MiteConsciousState.FALLING_ASLEEP);
					net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
							new MiteSleepSignalPayload(MiteSleepSignalPayload.START_FALLING_ASLEEP));
				}
			}
		}
	}

	/** canonical {@code js:708-716}（+ FS-SLEEP-13：清掉端口表示分叉留下的床位残留）。 */
	private static void mite$wakeAllPlayersGently(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue; // canonical js:708-716: ghosts are not woken.
			}
			if (player instanceof MiteConsciousStateHolder holder) {
				MiteConsciousState state = holder.mite$getConsciousState();

				if (state == MiteConsciousState.FALLING_ASLEEP || state == MiteConsciousState.SLEEPING) {
					// jv:1063-1064: synchronize time before fading awake; remain in bed until manual exit.
					com.mite.content.MiteDimensionTimesPayload.send(player);
					holder.mite$setConsciousState(MiteConsciousState.WAKING_UP);
					net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
							new MiteSleepSignalPayload(MiteSleepSignalPayload.START_WAKING_UP));
				} else if (player.getSleepingPos().isPresent()
						&& !(level.getBlockState(player.getSleepingPos().orElseThrow()).getBlock()
								instanceof net.minecraft.world.level.block.BedBlock)) {
					// R196 uf.inBed():1523-1525 = `bed_location != null && 该处仍是床` ⇒ 床方块已消失才算「人不在床上」，
					// 此时 wakeUpPlayer(true,null)（FS-SLEEP-13 收尾）。白天合法躺床不被误弹（FS-SLEEP-09）。
					player.stopSleepInBed(true, true);
				}
			}
		}
	}
}
