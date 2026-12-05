package com.mite.mixin;

import com.mite.content.MiteLongDistanceSound;
import com.mite.content.MiteLongDistanceSoundPayload;
import com.mite.content.MiteSpooked;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 环境音/远距音**距离分流**（canonical `og.y():157-173`）：
 * <pre>
 * if (this.T() && this.ab.nextInt(1000) < this.a_++) {          // 节拍：T()=未死亡；a_ 计数，重置 = -o()（o()=80）
 *    this.a_ = -this.o();
 *    if (this.q.I) { return; }                                  // **客户端直接返回**（环境音只由服务端派发）
 *    double d = this.distanceToNearestPlayer();                 // abw:5117-5136：最近「非 ghost」玩家，>256² 视为无玩家
 *    if (d <= 16.0) { this.makeLivingSound(); }                 // og:127-140：受惊(50%)⇒aO()(受伤音)；否则 r()
 *    else if (d <= 64.0) { this.makeLongDistanceLivingSound(); }// og:142-147 ⇒ getLongDistanceLivingSound()
 * }
 * </pre>
 *
 * <p>端口：现代门在 `Mob.baseTick()`（`isAlive() && nextInt(1000) < ambientSoundTime++`，重置 =
 * `-getAmbientSoundInterval()` = **80**，与 R196 `o()`=80 同值）⇒ `playAmbientSound()`；**无任何距离判定**。
 * 故本 mixin 在 `playAmbientSound()` HEAD 处按 R196 分流：
 * <ul>
 *   <li>**客户端一律 cancel**（R196 `og.y():163` 的 `if (world.I) return;`）；</li>
 *   <li>服务端 `d <= 16`：受惊分支（`isSpooked() && nextInt(2)==0`）⇒ **cancel 并播受伤音**；
 *       否则**不 cancel** ⇒ 现代原样播 `getAmbientSound()`（各 mob 已按 R196 `r()` 接好）；</li>
 *   <li>服务端 `16 < d <= 64`：**cancel** 现代环境音，改发 {@link MiteLongDistanceSoundPayload}
 *       （R196 `jo:36-39`：只给同维度、<64 格、**自身露天**的玩家）；</li>
 *   <li>服务端 `d > 64` 或无玩家：**cancel**（R196 该 tick 无声）。</li>
 * </ul>
 *
 * <p><b>登记偏差</b>：① R196 `T()` = `!M && aN() > 0`（of:977-980），端口用现代门（`isAlive()` 已在 `Mob.baseTick` 判定）
 * ⇒ 相当；② 现代 `ambientSoundTime` 计数器与 R196 `a_` 同构（同 1000/80 常数）但**各侧独立推进**，
 * 端口把发声收敛到服务端（与 R196 一致）；③ R196 `makeSound(s)` 用 **per-sound** `getSoundVolume(String)`/
 * `getSoundPitch(String)`（`of:1520-1526`），端口用现代单值 `makeSound(event)`（`getSoundVolume()`/`getVoicePitch()`）
 * —— 与已落 5 个 mob 族同口径，保留登记；④ `fleeing`（`sf` 自有状态）端口未移植 ⇒ 狼嚎条件缺该项（见
 * `tasks/b-roll12-sound-batch-open.md`）。
 * <p><b>与 spooked 分支的先后/互斥关系（canonical 顺序）</b>：`og.y():167-172` 的**距离分流在外层**；
 * `makeLivingSound():127-140` 是**内层**（先 `isSpooked() && nextInt(2)==0` ⇒ `aO()` 并 `return`，**否则才** `r()`）
 * ⇒ 二者**不是并列**：spooked 命中时**完全替代** `r()`（互斥），未命中才落 `r()`。本 mixin 的 `≤16` 分支
 * 逐字复现该嵌套（受惊命中 ⇒ cancel 并播受伤音；否则**不 cancel** ⇒ 现代 `getAmbientSound()`＝各 mob 已接的 `r()`）。
 *
 * <p><b>关于「抑制现代环境音」的作用域（GM roll12 约束③）</b>：本 mixin 的两处 cancel **都不是顺手全局静音**，
 * 而是 R196 自身的语义：① 客户端 cancel ⇔ `og.y():163 if (this.q.I) { return; }`（R196 的环境音**只由服务端派发**，
 * 客户端从不本地播）；② 服务端 `d>64` 或无玩家 cancel ⇔ `og.y():167-172` 只有在 `≤16` 才 `makeLivingSound()`、
 * `≤64` 才走远距音 ⇒ **R196 在 >64 处本就没有环境音**。⇒ 端口与 R196 的分布一致：`≤16` 环境音、`16–64` 仅远距音、
 * `>64` 静默。（未改动任何其它音效通道；远距音只经 `MiteLongDistanceSoundPayload` 独立通道。）
 */
@Mixin(Mob.class)
public class R196LivingSoundMixin {
	@org.spongepowered.asm.mixin.Shadow
	private void resetAmbientSoundTime() { throw new AssertionError(); }

	/** Mob.playHurtSound:297-299 adds an ambient-counter reset absent from og/of damage paths. */
	@org.spongepowered.asm.mixin.injection.Redirect(method = "playHurtSound", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Mob;resetAmbientSoundTime()V"))
	private void mite$keepR196LongDistanceCounter(Mob mob) {
		if (!(mob instanceof MiteLongDistanceSound)) this.resetAmbientSoundTime();
	}

	@Inject(method = "playAmbientSound", at = @At("HEAD"), cancellable = true)
	private void mite$r196LivingSoundSplit(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;

		if (self.level().isClientSide()) {
			// canonical og.y():163 —— 客户端不发声（服务端广播）。
			ci.cancel();
			return;
		}

		float distance = mite$distanceToNearestPlayer(self);

		if (distance <= 16.0F) {
			// canonical og.makeLivingSound():127-140 —— 受惊且 50% 概率改用受伤音 aO()；否则保持现代环境音。
			if (self instanceof MiteSpooked spooked && spooked.mite$isSpooked() && self.getRandom().nextInt(2) == 0) {
				SoundEvent hurt = ((LivingEntitySoundInvoker) (Object) self)
						.mite$invokeGetHurtSound(self.damageSources().generic());

				if (hurt != null) {
					ci.cancel();
					self.makeSound(hurt);
				}
			}

			return;
		}

		// 16–64 ⇒ 远距音；>64 或无玩家 ⇒ 无声。
		ci.cancel();

		if (distance <= 64.0F && self instanceof MiteLongDistanceSound longDistance) {
			MiteLongDistanceSound.Sound sound = longDistance.mite$getLongDistanceSound();

			if (sound != null) {
				mite$sendLongDistance(self, sound);
			}
		}
	}

	/**
	 * canonical {@code abw.distanceToNearestPlayer(double,double,double):5117-5136}：最近**非 ghost**
	 * （R196 的创造/旁观等价）玩家的欧氏距离；最小平方距离 {@code > 65536.0}（=256²）时视为**无玩家**
	 * （返回 {@code Float.MAX_VALUE}）。
	 */
	private static float mite$distanceToNearestPlayer(Mob self) {
		ServerLevel level = self.level() instanceof ServerLevel serverLevel ? serverLevel : null;

		if (level == null) {
			return Float.MAX_VALUE;
		}

		double nearestSq = Double.MAX_VALUE;

		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue;
			}

			double dx = player.getX() - self.getX();
			double dy = player.getY() - self.getY();
			double dz = player.getZ() - self.getZ();
			double distanceSq = dx * dx + dy * dy + dz * dz;

			if (distanceSq < nearestSq) {
				nearestSq = distanceSq;
			}
		}

		return nearestSq > 65536.0 ? Float.MAX_VALUE : (float) Math.sqrt(nearestSq);
	}

	/**
	 * canonical {@code jo.playLongDistanceSound:36-39} + {@code hn.sendToAllOutdoorsNearExcept:681-693}：
	 * 只发给**同维度**、**距该实体 < 64 格**、且**自身露天**的玩家；客户端再按 {@code 16 <= d <= 64} 播
	 * （{@code bln:342-353}）。
	 */
	private static void mite$sendLongDistance(Mob self, MiteLongDistanceSound.Sound sound) {
		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		MiteLongDistanceSoundPayload payload = new MiteLongDistanceSoundPayload(sound.event().location().toString(),
				(float) self.getX(), (float) self.getY(), (float) self.getZ(), sound.volume(), sound.pitch());

		for (ServerPlayer player : level.players()) {
			double dx = player.getX() - self.getX();
			double dy = player.getY() - self.getY();
			double dz = player.getZ() - self.getZ();

			if (dx * dx + dy * dy + dz * dz >= 64.0 * 64.0) {
				continue;
			}

			// hn:681-693: same per-player outdoors graph as the canonical emitter.
			if (!com.mite.content.MiteOutdoors.isOutdoors(player.level(), player.blockPosition())) {
				continue;
			}

			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
		}
	}
}
