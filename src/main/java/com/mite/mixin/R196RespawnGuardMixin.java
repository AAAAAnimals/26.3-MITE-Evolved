package com.mite.mixin;

import com.mite.content.MiteLevel;
import com.mite.player.MitePlayerData;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 主线 01 P1-1 / P1-2：死亡经验惩罚（{@code respawn_experience}）与重生 60 tick 免伤（{@code bT}）。
 *
 * <p><b>canonical</b>（{@code reference/MITE-R196-verified-src/}）逐行依据：
 * <ul>
 *   <li>P1-1 结算 {@code jv.java:893-926 public void a(nb) ...}：掉落({@code :896})与统计({@code :909})之后
 *       {@code :910-914}
 *       {@code if (this.bJ < getExperienceRequired(1)) { this.respawn_experience = this.bJ - getExperienceRequired(1);
 *       if (this.respawn_experience < getExperienceRequired(-40)) { this.respawn_experience = getExperienceRequired(-40); } }}
 *       ⇒ <b>仅</b>总经验 &lt; 20 时重算；≥20 时**保留旧值**（不是置 0）。上界不夹（下限 {@code -800}）。</li>
 *   <li>P1-1 消费 {@code hn.java:298-300}：先造新玩家 {@code jv var7 = new jv(...)}，紧接
 *       {@code var7.bJ = par1EntityPlayerMP.respawn_experience;}，再 {@code :316 var7.a(old, par3)}
 *       ⇒ 先写重生经验，后由 {@code uf.java:2014-2029 a(uf,boolean)}（{@code par2} = restoreAll，
 *       否则看 {@code keepInventory}）用旧玩家的 {@code bJ} 覆盖；两条路径都不命中时保留重生经验。</li>
 *   <li>P1-1 持久化 {@code jv.java:121 par1NBTTagCompound.e("respawn_experience")} /
 *       {@code jv.java:224 par1NBTTagCompound.a("respawn_experience", this.respawn_experience);}
 *       ⇒ 字段在 {@link PlayerMixin}（{@code MitePlayerData} 接口）。</li>
 *   <li>P1-2 置位 {@code jv.java:928-932 afterRespawn() { ...; this.bT = 60; }}（死亡与末地返回共用
 *       {@code hn.a(jv,int,boolean)} 末尾 {@code :347}），递减 {@code jv.java:731-733}
 *       {@code if (this.bT > 0) { this.bT--; }}，豁免/拦截 {@code jv.java:935-939}
 *       {@code boolean var3 = this.b.V() && this.b.Z() && "fall".equals(damage.getSource().o);
 *       if (!var3 && this.bT > 0 && damage.getSource() != nb.i) { return null; }}</li>
 * </ul>
 *
 * <p><b>语义换算（现代宿主）</b>：{@code this.b.V()} = 专用服务端（{@code MinecraftServer.java:1320 isDedicatedServer()}，
 * canonical {@code bkz.java:135} 集成服 false / {@code is.java:509} 专用服 true）；{@code this.b.Z()} = PvP 开启
 * （{@code MinecraftServer.java:987-993 Z()/g(boolean)} 读写同一个 {@code A} 字段；{@code is.java:101 this.g(true)} 即
 * 专用服强制 PvP；{@code jv.java:958-961 a(uf)} 也用 {@code Z()} 当 PvP 门）⇒ 现代读
 * {@code overworld().isPvpAllowed()}（canonical 读 {@code worldServers[0]}）。{@code nb.i} = outOfWorld
 * （{@code DamageTypes.java:24 "out_of_world"} / {@code :79 new DamageType("outOfWorld", 0.0F)}）。
 */
@Mixin(ServerPlayer.class)
public abstract class R196RespawnGuardMixin {

	/** {@code jv.java:29 private int bT = 0;} + {@code :931 this.bT = 60;}（运行期值，canonical 不入存档）。 */
	@Unique
	private int mite$respawnInvulnerabilityTicks;

	/**
	 * {@code jv.java:910-914}：死亡时结算重生经验。
	 *
	 * <p>位置说明：canonical 在掉落/统计之后，现代 {@code ServerPlayer.die:893-953} 全程不改
	 * {@code totalExperience}，故 TAIL 读到的值与 HEAD 相同，取 TAIL 更贴近原顺序。
	 */
	@Inject(method = "die(Lnet/minecraft/world/damagesource/DamageSource;)V", at = @At("TAIL"))
	private void mite$recordRespawnExperience(DamageSource source, CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		int levelOneRequirement = MiteLevel.experienceRequired(1);   // uf:580-582 => 20
		if (self.totalExperience < levelOneRequirement) {
			int respawnExperience = self.totalExperience - levelOneRequirement;
			int floor = MiteLevel.experienceRequired(-40);           // uf:580-582 => -800
			if (respawnExperience < floor) {
				respawnExperience = floor;
			}
			((MitePlayerData) self).mite$setRespawnExperience(respawnExperience);
		}
	}

	/** {@code hn.java:300 var7.bJ = par1EntityPlayerMP.respawn_experience;}：先于经验复制写入。 */
	@Inject(method = "restoreFrom(Lnet/minecraft/server/level/ServerPlayer;Z)V", at = @At("HEAD"))
	private void mite$seedRespawnExperience(ServerPlayer oldPlayer, boolean restoreAll, CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		// 覆盖顺序由宿主保证：restoreFrom:1668/:1673 transferInventoryXpAndScore 对应 uf:2014-2029 的
		// `this.bJ = par1EntityPlayer.bJ`，会在这行之后把 restoreAll / keepInventory 两种情形的旧经验盖回来。
		self.totalExperience = ((MitePlayerData) oldPlayer).mite$getRespawnExperience();
	}

	/**
	 * {@code hn.java:347 var7.afterRespawn();}（重生末尾）：{@code jv.java:928-932 this.bT = 60;}
	 * 连同 {@code uf.java:584-599/:605-607} 的「等级与经验条由总经验推导」一起落地。
	 *
	 * <p>递增/复制的最终值在此刻已定型（HEAD 已写重生经验，宿主已按 restoreAll/keepInventory 覆盖过），
	 * 故这里按 R196 曲线重算 level/progress；{@code PlayerList.java:425} 随后发送的
	 * {@code ClientboundSetExperiencePacket} 即取此处的值。
	 */
	@Inject(method = "restoreFrom(Lnet/minecraft/server/level/ServerPlayer;Z)V", at = @At("TAIL"))
	private void mite$finishRespawn(ServerPlayer oldPlayer, boolean restoreAll, CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		// uf:584-599 getExperienceLevel(experience)（创造模式负经验 => 0）
		self.experienceLevel = MiteLevel.experienceLevel(self.totalExperience, self.isCreative());
		int low = MiteLevel.experienceRequired(self.experienceLevel);
		int high = MiteLevel.experienceRequired(self.experienceLevel + 1);
		// uf:605-607 getLevelProgress() = bar_xp / (req(L+1) - req(L))
		self.experienceProgress = (float) (self.totalExperience - low) / (high - low);
		// jv:931：死亡重生（restoreAll=false）与末地返回/换维度（true）都走 hn.a(...) => 无条件置 60。
		this.mite$respawnInvulnerabilityTicks = 60;
	}

	/** {@code jv.java:731-733}：每 tick 递减一次保护期。 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$tickRespawnGuard(CallbackInfo ci) {
		if (this.mite$respawnInvulnerabilityTicks > 0) {
			this.mite$respawnInvulnerabilityTicks--;
		}
	}

	/**
	 * {@code jv.java:935-939}：保护期内除「专用服 PvP 下的坠落伤害」（var3）与 outOfWorld 外一律免伤
	 * （canonical 直接 {@code return null}，不进入 super，也不产生受击音效/无敌帧）。
	 */
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void mite$blockDamageDuringRespawnGuard(ServerLevel level, DamageSource source, float damage,
			CallbackInfoReturnable<Boolean> cir) {
		if (this.mite$respawnInvulnerabilityTicks <= 0) {
			return;
		}

		MinecraftServer server = level.getServer();
		boolean pvpFall = server.isDedicatedServer()                       // jv:936 this.b.V()
				&& server.overworld().isPvpAllowed()                      // jv:936 this.b.Z()
				&& source.is(DamageTypes.FALL);                            // jv:936 "fall".equals(...)

		if (!pvpFall && !source.is(DamageTypes.FELL_OUT_OF_WORLD)) {      // jv:937 damage.getSource() != nb.i
			cir.setReturnValue(false);
		}
	}
}
