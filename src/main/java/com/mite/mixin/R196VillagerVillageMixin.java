package com.mite.mixin;

import java.util.List;

import com.mite.content.MiteVillageData;
import com.mite.content.MiteVillageManager;
import com.mite.content.MiteVillageRuntime;
import com.mite.content.MiteVillageVillager;
import com.mite.content.MiteVillagerTrades;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.MerchantOffer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 villager village update (ub.bk():62-100) - village binding, position report, trade settlement.
 *
 * <pre>
 * if (--bq &lt;= 0) {                                    // 70 + rand.nextInt(50)
 *    world.A.a(floor(x), floor(y), floor(z));          // report position -> rm scans 16x4x16 for doors
 *    bq = 70 + rand.nextInt(50);
 *    bp = world.A.a(x, y, z, 32);                      // nearest village within radius 32
 *    if (bp == null) bR();                             // no village: on.br = -1 -> clearHome()
 *    else { t c = bp.a(); b(c.a, c.b, c.c, (int)(bp.b() * 0.6F)); }   // restrict to village centre * 0.6
 * }
 * if (!bW() &amp;&amp; bv &gt; 0) { this.bv--;
 *    if (bv &lt;= 0) {
 *       if (bw) {                                      // settlement 40 ticks after a trade
 *          for (abl r : bu) if (r.g()) r.a(rand.nextInt(6) + rand.nextInt(6) + 2);   // raise maxUses
 *          q(1);                                       // append one more offer
 *          bw = false;
 *          if (bp != null &amp;&amp; by != null) { setEntityState(villager_pleased); bp.a(by, 1); }   // reputation +1
 *       }
 *       c(new nj(ni.l.H, 200, 0));                      // ni.l = potion id 10 = regeneration 200 ticks
 *    }
 * }
 * </pre>
 *
 * <p><b>Registered (approximation)</b>: modern MerchantOffer has no setMaxUses -> resetUses() is used as
 * an equivalent (R196 raises the cap), while both nextInt(6) calls are still consumed per canonical to keep
 * the random stream identical.
 *
 * <p><b>bz（全村声望 +5）</b>：R196 {@code ub.bz} 由 {@code ub.bX():510-512} 置 true，唯一调用方是
 * <b>治愈完成</b> {@code tw.bW():343}（尸化村民恢复生成新村民时 {@code var1.bX()}）；{@code ub.bk():73-76}
 * 在**扫描到村庄**的分支里消费 {@code bz} → {@code bp.b(5)}（{@code rj.b(int):391-395} 全村声望 +5）。
 * 端口经 {@link MiteVillageVillager#mite$onCuredIntoVillage()}（由 {@code ZombieVillagerCureEventMixin} 在
 * 治愈返回村民上调用）接线；未找到村庄时**不消费**（与 canonical 的 else 分支一致，留待下次扫描）。
 */
@Mixin(Villager.class)
public abstract class R196VillagerVillageMixin implements MiteVillageVillager {
	/** R196 {@code ub.bq}：村庄扫描冷却。 */
	@Unique
	private int mite$villageScanCooldown;
	/** R196 {@code ub.bv}：成交冷却（40）。 */
	@Unique
	private int mite$tradeCooldown;
	/** R196 {@code ub.bw}：成交待结算标记。 */
	@Unique
	private boolean mite$tradeCompleted;
	/** R196 {@code ub.by}：最近交易玩家名。 */
	@Unique
	private String mite$lastTraderName;
	/** R196 {@code ub.bp}：所属村庄。 */
	@Unique
	private MiteVillageRuntime mite$village;
	@Unique private int mite$breedReadinessUntil;

	@Override
	public void mite$showBreedReadiness() {
		this.mite$breedReadinessUntil = ((Villager) (Object) this).tickCount + 40;
	}

	@Override
	public boolean mite$isShowingBreedReadiness() {
		Villager self = (Villager) (Object) this;
		return self.isAlive() && self.tickCount < this.mite$breedReadinessUntil;
	}

	/** R196 {@code ub.bz}：治愈生成时置位；下次扫描到村庄时全村声望 +5。 */
	@Unique
	private boolean mite$villageReputationGrant;

	@Override
	public void mite$onCuredIntoVillage() {
		// R196 ub.bX():510-512：this.bz = true（唯一调用方 tw.bW():343 治愈完成）。
		this.mite$villageReputationGrant = true;
	}

	@Override
	public void mite$onTradeCompleted(String playerName) {
		// R196 ub.a(abl):261-273：仅当成交的是列表末条时设置（调用方判定）。
		this.mite$tradeCooldown = 40;
		this.mite$tradeCompleted = true;
		this.mite$lastTraderName = playerName;
	}

	@Override
	public MiteVillageRuntime mite$getVillage() {
		return this.mite$village;
	}

	/** R196 {@code q(1)} 追加交易用：职业编号取 {@link com.mite.content.MiteProfessionHolder}。 */
	@Unique
	private static int mite$professionId(Villager self) {
		return self instanceof com.mite.content.MiteProfessionHolder holder
				? holder.mite$getProfessionId().orElse(0)
				: 0;
	}

	/** A-352: only the R196 door/population-driven path in MiteVillageData may spawn village golems.
	 * rj:31-65 gates population/10, doors > 20 and nextInt(7000), then tries at most ten positions.
	 * Keep panic behavior, door scanning and that existing generator; cancel only the modern bypass.
	 */
	@Inject(method = "spawnGolemIfNeeded(Lnet/minecraft/server/level/ServerLevel;JI)V",
			at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$r196DisableModernGolemSpawn(ServerLevel level, long timestamp, int minVillagers, CallbackInfo ci) {
		ci.cancel();
	}

	/** The R196 hurt hook dispatches its own feedback; keep the host reputation callback intact. */
	@com.llamalad7.mixinextras.injector.v2.WrapWithCondition(method = "setLastHurtByMob",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;broadcastEntityEvent(Lnet/minecraft/world/entity/Entity;B)V"))
	private boolean mite$skipDuplicateHurtParticles(net.minecraft.world.level.Level level,
			net.minecraft.world.entity.Entity entity, byte event) {
		return event != net.minecraft.world.entity.EntityEvent.VILLAGER_ANGRY;
	}

	/** R196 {@code ub.bk():62-100}：村庄扫描与交易结算。 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$r196VillageTick(CallbackInfo ci) {
		Villager self = (Villager) (Object) this;

		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		if (--this.mite$villageScanCooldown <= 0) {
			BlockPos pos = self.blockPosition();
			MiteVillageManager manager = MiteVillageData.get(level).manager();
			manager.queuePosition(pos.getX(), pos.getY(), pos.getZ());
			this.mite$villageScanCooldown = 70 + self.getRandom().nextInt(50);
			this.mite$village = manager.nearestVillage(pos.getX(), pos.getY(), pos.getZ(), 32);

			if (this.mite$village == null) {
				// R196 ub.bR()（on.br = -1）：无村庄 → 清除活动范围限制。
				self.clearHome();
			} else {
				// R196 ub.b(村中心, (int)(村庄半径 * 0.6))：把活动范围限制在村庄中心附近。
				self.setHomeTo(new BlockPos(this.mite$village.centerX(), this.mite$village.centerY(),
						this.mite$village.centerZ()), (int) (this.mite$village.radius() * 0.6F));

				// R196 ub.bk():73-76：治愈生成（bz）→ 扫描到村庄即全村声望 +5（rj.b(int):391-395）。
				if (this.mite$villageReputationGrant) {
					this.mite$villageReputationGrant = false;
					this.mite$village.addReputationToAll(5);
				}
			}
		}

		if (self.getTradingPlayer() == null && this.mite$tradeCooldown > 0 && --this.mite$tradeCooldown <= 0) {
			if (this.mite$tradeCompleted) {
				// ub:84-89 / abl:57-62: retain uses; increase the saved limit.
				if (self.getOffers().size() > 1) {
					for (MerchantOffer offer : self.getOffers()) {
						if (offer.isOutOfStock()) {
							((com.mite.content.MiteMerchantOfferState) (Object) offer).mite$increaseMaxUses(
									self.getRandom().nextInt(6) + self.getRandom().nextInt(6) + 2);
						}
					}
				}

				this.mite$tradeCompleted = false;

				// R196 ub.bk():87-89：q(1) 追加 1 条交易（在成交结算时，而非成交瞬间）。
				if (self instanceof MiteVillageVillager holder) {
					List<MerchantOffer> pool = MiteVillagerTrades.buildPool(mite$professionId(self), self.getRandom(),
							self.getOffers().size(), level.registryAccess());

					if (!pool.isEmpty()) {
						com.mite.content.MiteMerchantRecipes.addOrReplace(self.getOffers(), pool.get(0));
					}
				}

				if (this.mite$village != null && this.mite$lastTraderName != null) {
					// R196 ub.bk():95 EnumEntityState.villager_pleased → happyVillager 粒子（现代等价字节 14）。
					// 原由现代 rewardTradeXp→lastTradedPlayer→customServerAiStep 广播，A04 截断成交 XP 后改在此按 R196 时机补发。
					level.broadcastEntityEvent(self, (byte) 14);
					this.mite$village.addReputation(this.mite$lastTraderName, 1); // ub:95-96: particle and persistent +1, no message.
				}
			}

			self.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0), self);
		}
	}
}
