package com.mite.mixin;

import com.mite.content.MiteVillageData;
import com.mite.content.MiteVillageManager;
import com.mite.content.MiteVillageRuntime;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 村庄声望：**铁傀儡**（{@code sd}，“VillagerGolem”，{@code nt:202}）**死亡**时对最后攻击者的声望惩罚。
 *
 * <pre>
 * sd.java:39-44   bk():      this.bp = this.q.A.a(floor(x), floor(y), floor(z), 32);   // 缓存所属村庄
 * sd.java:205-207 bW():      return this.ah.a(16);                                     // 数据位 16 = isPlayerCreated
 * sd.java:218-225 a(nb ds):  // == of.java:869 a(nb) == onDeath(DamageSource)，**不是每次受击**
 *    if (!this.bW() &amp;&amp; this.aS() != null &amp;&amp; this.bp != null) {
 *       this.bp.a(this.aS().c_(), -5);      // rj.a(String,int):304-309 → clamp [-30,10]
 *    }
 *    super.a(par1DamageSource);             // 声望先扣、super（掉落/经验）后跑，与 ub:225-244 同构
 * of.java:1347    aS():      this.aS —— 最后攻击者（由 of.java:343 b(of) 置位，调用点在 of.java:830-834）
 * </pre>
 *
 * <p><b>落点修正（2026-10-30）</b>：旧版本注入 {@code hurtServer} TAIL ⇒ **每次受击都 −5**，与 canonical 的
 * 一次性 onDeath 回调不符（连砍 6 刀会把玩家从 0 直接压到 −30，而 R196 只扣一次 −5）。现改为 {@code die} HEAD，
 * 逐句对齐 {@code sd.java:218-225}（与 {@code R196VillagerReputationMixin:86-107} 的 {@code ub.a(nb):225-244}
 * 同一落点语义）。
 *
 * <p>{@code bW()}（{@code sd.java:205-207}）= {@code isPlayerCreated}，玩家自建铁傀儡不参与村庄声望。
 * {@code this.aS()} = 最后攻击者，现代等价 {@code LivingEntity.getLastHurtByMob()}（由
 * {@code LivingEntity.java:1357-1363 resolveMobResponsibleForDamage → setLastHurtByMob} 在伤害路径置位）。
 * {@code this.bp} = R196 缓存的所属村庄；端口按既有约定在回调时以半径 32 现查最近村庄（等价 R196 的 32 半径缓存，
 * 见 {@code sd.java:39}）。
 */
@Mixin(IronGolem.class)
public class R196IronGolemReputationMixin {
	@Inject(method = "die", at = @At("HEAD"))
	private void mite$r196GolemDied(DamageSource source, CallbackInfo ci) {
		IronGolem self = (IronGolem) (Object) this;

		// canonical `EntityFireElemental extends tm`（`sd` 之外的类）：火元素**不**参与村庄声望（SF-0019）。
		if (self instanceof com.mite.content.MiteFireElemental) {
			return;
		}

		// R196 sd:220 `!this.bW()` = !isPlayerCreated（数据位 16，sd:205-207）。
		if (self.isPlayerCreated()) {
			return;
		}

		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}

		Entity attacker = self.getLastHurtByMob();   // of.java:1347 aS()

		if (attacker == null) {
			return;
		}

		MiteVillageRuntime village = nearestVillage(level, self);

		if (village == null) {
			return;
		}

		// R196 sd:221 `this.bp.a(this.aS.c_(), -5)`（rj.a(String,int):304-309 clamp [-30,10]）。
		String name = mite$attackerName(attacker);
		int value = village.addReputation(name, -5);   // O-293
		com.mite.content.MiteVillageFeedback.notifyReputation(level, name, value);
	}

	/** R196 {@code nn.c_()}（命令发送者名）：玩家取 profile 名，其余取显示名。 */
	private static String mite$attackerName(Entity attacker) {
		return attacker instanceof Player player ? player.getGameProfile().name() : attacker.getName().getString();
	}

	private static MiteVillageRuntime nearestVillage(ServerLevel level, IronGolem self) {
		// sd:220-221 读 bk() 缓存的 bp（70+rand(50) 刻刷新），不是死亡时现查；原版铁傀儡由 R196IronGolemVillageMixin 维护缓存。
		if (net.minecraft.resources.Identifier.withDefaultNamespace("iron_golem")
				.equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(self.getType()))) {
			return ((com.mite.content.MiteGolemVillageAccess) self).mite$village();
		}
		MiteVillageManager manager = MiteVillageData.get(level).manager();
		return manager.nearestVillage(self.blockPosition().getX(), self.blockPosition().getY(),
				self.blockPosition().getZ(), 32);
	}
}
