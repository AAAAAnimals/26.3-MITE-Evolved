package com.mite.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/**
 * R196 {@code tm.attackEntityAsMob}（{@code tm.java:39-103} 静态版 / {@code :97-160} 实例版）的**命中后段**。
 *
 * <pre>
 * tm.java:74-92（after {@code result.entityWasNegativelyAffected()}）
 *   :74-77  knockback_bonus     → 现代 {@code Mob.causeExtraKnockback}+{@code getKnockback}（含击退附魔）
 *   :78-80  if (fire_aspect &gt; 0) target.d(fire_aspect * 4)
 *                              → beforeThorns（native fire_aspect post_attack disabled）
 *   :79-81  if (attacker.af() &amp;&amp; !attacker.hasHeldItem()
 *               &amp;&amp; attacker.ab.nextFloat() &lt; attacker.q.r * 0.3F)
 *              target.d(2 * attacker.q.r);              ← **本类**：燃烧的空手怪按难度点火
 *   :83-89  abh.a(attacker, target, attacker.ab)       → R196ThornsMixin（caller invokes EnchantmentHelper）
 *   :87-89  aaw.getStunModifier(attacker, target) &gt; Math.random() * 10.0
 *              → target.c(new nj(ni.d.H, stunning * 50, stunning * 5))   ← **本类**
 *   :92     attacker.heal(aaw.getVampiricTransfer(attacker, target, result.getAmountOfHealthLost()),
 *                         EnumEntityFX.vampiric_gain)                  ← **本类**
 *   :94-96  if (target instanceof uf) attacker.refreshDespawnCounter(-9600)
 *              → 现代无「玩家目标即重置消失计数」的对应语义（怪物不持久消失），登记为不建模
 * </pre>
 *
 * <p><b>为什么单独抽类</b>：canonical 的 stun/vampiric 公式（{@code aaw.java:351-353}、{@code :367-383}）与
 * 玩家侧（{@code uf:1225-1232}，端口 {@code PlayerAttackMixin}）**同源**；本类按同一套公式给**怪物侧**用，
 * 只差「抽取流」：canonical 玩家/怪物都用各自实体的 {@code Random}（{@code this.ab}）与 {@code Math.random()}
 * （stun/vampiric），端口沿用同一分工。
 *
 * <p>BloodMoonMeleeMixin handles fire before the host post-attack effects;
 * R196MobMeleeExtrasMixin handles stun and vampiric afterwards. Elementals call both phases directly.
 * The host accepted-hit boolean is not the full R196 damage result.
 *
 * <p><b>适配说明</b>：
 * <ul>
 *   <li>{@code ni.d.H} 在端口（含玩家侧既有实现）统一映射为现代 {@code MobEffects.SLOWNESS}（同持续时间/等级）。</li>
 *   <li>{@code af()} = {@code nn.af():2155-2157} {@code canCatchFire() &amp;&amp; (fire &gt; 0 || inLava())}；
 *       端口惯用写法为 {@code isOnFire() || (isInLava() &amp;&amp; !fireImmune())}（与 {@code MiteLivestockFleeGoal:106-109}
 *       同一口径），{@code canCatchFire()==false} 的族（凝胶方块）由自身 {@code igniteForTicks} 覆写拦下。</li>
 *   <li>{@code target.d(int)} = {@code nn.d(int):618-627}：{@code seconds &gt;= 1 && canCatchFire()} 才生效，
 *       火焰刻数 = {@code seconds * 20 + 10}，再经 {@code abg.a(nn,int):146-153} 按**穿着护甲的防火附魔总等级**
 *       {@code ticks -= floor(ticks * level * 0.15F)}，最后取 {@code max(现有, 新值)}（现代 {@code igniteForTicks} 即 max 语义）。</li>
 * </ul>
 *
 * <p><b>未游戏验证</b>。
 */
public final class MiteMobAttack {
	private MiteMobAttack() {
	}

	/** tm:75-89: fire aspect, then burning-attacker RNG, BEFORE the caller runs thorns. */
	public static void beforeThorns(ServerLevel level, Mob self, Entity target, int fireAspect) {
		if (fireAspect > 0) ignite(target, fireAspect * 4);
		igniteFromBurningAttacker(level, self, target);
	}

	/**
	 * canonical {@code tm.java:79-81}（F-0685 拆分包）：
	 * {@code if (attacker.af() && !attacker.hasHeldItem() && attacker.ab.nextFloat() < attacker.q.r * 0.3F) target.d(2 * attacker.q.r)}。
	 *
	 * <p>抽随机是**无条件**的（在 {@code d()} 之前）：难度 0 时 {@code d(0)} 不生效，但随机数照样被消费。
	 */
	public static void igniteFromBurningAttacker(ServerLevel level, Mob self, Entity target) {
		int difficulty = level.getDifficulty().getId();

		if (isBurning(self) && self.getMainHandItem().isEmpty()
				&& self.getRandom().nextFloat() < difficulty * 0.3F) {
			ignite(target, 2 * difficulty);
		}
	}

	/**
	 * canonical {@code tm.java:87-92}（F-0685 拆分包）：stun（{@code aaw.getStunModifier:351-353}）+ vampiric
	 * （{@code aaw.getVampiricTransfer:367-383}）。非生物目标（{@code target instanceof uf} 之外）直接返回，
	 * 与 canonical「只在 {@code nn} 目标上抽 stun/vampiric」一致。
	 */
	public static void stunAndVampiric(ServerLevel level, Mob self, Entity target, float inflictedDamage) {
		if (!(target instanceof LivingEntity living)) {
			return;
		}

		// :87-89 stun：aaw.getStunModifier:351-353 = aau.stun 在手持物上的等级。
		int stunning = MiteEnchantments.itemLevel(self.getMainHandItem(), "mite:stun");

		if (stunning > Math.random() * 10.0) {
			living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, stunning * 50, stunning * 5), self);
		}

		applyVampiric(level, self, living, inflictedDamage);
	}

	/** of:641-647,666-676: play the gain effect only if integer health increased. */
	public static void applyVampiric(ServerLevel level, LivingEntity attacker, LivingEntity target, float inflictedDamage) {
		int transfer = vampiricTransfer(attacker.getMainHandItem(), target, inflictedDamage);
		if (transfer == 0) return;

		int previousHealth = (int) attacker.getHealth();
		attacker.heal(transfer);
		if ((int) attacker.getHealth() > previousHealth) {
			MiteEntityFX.vampiricGain(level, attacker);
		}
	}

	/**
	 * canonical {@code nn.af():2155-2157} {@code canCatchFire() && (fire > 0 || inLava())}，
	 * 叠加子类覆写：{@code EntityFireElemental.af():149-152} 恒 {@code true}（火焰元素本体自带火焰，
	 * 不依赖 {@code isOnFire()}——这是 F-0685 的关键差异，否则难度点火分支对它永不触发）。
	 */
	public static boolean isBurning(Entity entity) {
		if (entity instanceof MiteFireElemental) {
			return true; // EntityFireElemental.af():149-152
		}

		return entity.isOnFire() || (entity.isInLava() && !entity.fireImmune());
	}

	/**
	 * canonical {@code nn.d(int):618-627}：{@code seconds >= 1 && canCatchFire()} 才生效；刻数
	 * {@code seconds * 20 + 10}，按护甲防火附魔（{@code abg.a(nn,int):146-153}）缩短，取 max。
	 *
	 * <p><b>减时必须留在唯一一处</b>：26.3 侧这两步已由 W04 的
	 * {@code com.mite.mixin.EntityFireProtectionMixin} 落在 {@code Entity} 上 ——
	 * {@code igniteForSeconds}（HEAD，补 {@code floor(seconds*20)+10}，见该文件 :38-44）→
	 * {@code igniteForTicks}（{@code ModifyVariable} HEAD，按 {@code MiteArmorProtection.wornLevel(..., FIRE)}
	 * 减 {@code lsD(ticks*level*0.15F)}，见 :46-60），而 {@code igniteForTicks} 自身实现
	 * {@code if (fire < ticks) fire = ticks} 的取大语义。因此这里**只**走秒数入口；
	 * 本类曾经自行算刻并再减一次防火，导致护甲防火被叠加两次（已移除）。
	 */
	public static void ignite(Entity target, int seconds) {
		if (seconds < 1 || target.fireImmune()) {
			return;
		}

		target.igniteForSeconds(seconds);
	}

	/** canonical {@code aaw.getVampiricTransfer:367-383}。 */
	public static int vampiricTransfer(ItemStack weapon, LivingEntity target, float inflictedDamage) {
		if (inflictedDamage <= 0.0F || !MiteEntityIdentity.isR196BiologicallyAlive(target)) {
			return 0;
		}

		int potential = MiteEnchantments.itemLevel(weapon, "mite:vampiric");

		if (Math.random() * 10.0 > potential) {
			return 0;
		}

		int transfer = (int) (inflictedDamage * 0.5F * Math.random());

		return transfer < 1 ? 1 : transfer;
	}
}
