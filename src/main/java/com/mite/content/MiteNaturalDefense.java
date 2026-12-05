package com.mite.content;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * R196 生物**天然防御**（{@code of.getNaturalDefense(nb)}）——进入 {@code Damage.applyTargetDefenseModifiers}
 * 的 {@code total_protection}（{@code of:1146-1163}，{@code Damage.java:211}）。
 *
 * <p>基类 {@code of:1121-1123} 返回 0；逐怪覆盖（**均在被 {@code nb.bypassesMundaneArmor()} 绕过时为 0**）：
 * <ul>
 *   <li>{@code EntityInfernalCreeper:9-10} = +2；</li>
 *   <li>{@code EntityEarthElemental:46-52} = +4（无参 {@code getNaturalDefense()} = 4.0F）；</li>
 *   <li>{@code EntityClayGolem:14-16}（extends EarthElemental）= 硬化黏土 ? +2 : +0；</li>
 *   <li>{@code EntityLongdead:43-45} = +1（守卫 {@code isGuardian()} +2）；</li>
 *   <li>{@code sm:290-291} = +4；{@code tl:20-21} = {@code getSize()*2}；
 *       {@code tv:227-228} = 魔法且间接 ? 10 : 基类。</li>
 * </ul>
 *
 * <p>加算位置：R196 在**护甲取整之后**累加（{@code of:1149-1162}：natural → armor（内部
 * {@code wh:319 tryFitToNearestInteger}）→ potion effects）。
 *
 * <p><b>已映射</b>：{@code MiteInfernalCreeper} +2、{@code MiteClayGolem}（硬化 ?2:0）、{@code MiteEarthElemental} +4、
 * {@code MiteLongdead} +1 / {@code MiteLongdeadGuardian} +2、凋灵 {@code sm} +4、女巫 {@code tv}（魔法间接 10）、
 * 岩浆怪 {@code tl}（{@code getSize()*2}）。
 */
public final class MiteNaturalDefense {
	private MiteNaturalDefense() {
	}

	/** R196 {@code of.getNaturalDefense(damage_source)}。 */
	public static float defense(LivingEntity entity, DamageSource source) {
		if (entity instanceof MiteInfernalCreeper) {
			return bypasses(source) ? 0.0F : 2.0F;
		}

		// R196 EntityClayGolem.getNaturalDefense:14-16 = isHardenedClay() ? 2.0F : 0.0F
		//（EntityEarthElemental.getNaturalDefense(source) = 0 + (bypass ? 0 : getNaturalDefense())）。
		if (entity instanceof MiteClayGolem golem) {
			return bypasses(source) || !golem.isHardenedClay() ? 0.0F : 2.0F;
		}

		// R196 sm.getNaturalDefense:290-291（凋灵）= `super.getNaturalDefense(damage_source) + 4.0F`。
		// **O-178 #3 亲核**：`sm extends tm`（`sm.java:3`），而全仓 `getNaturalDefense` 的声明只有
		// `EntityClayGolem:14 / EntityEarthElemental:46,51 / EntityInfernalCreeper:9 / EntityLongdead:43 / of:1121 / sm:290 / tl:20 / tv:227`
		// ⇒ **tm（以及 sm→tm 链上的任何中间类）不覆写** ⇒ sm 的 super = `of:1121` 的 `0.0F`；
		// 消费点 `of:1146-1152`（`getProtection`）**无条件**累加 `getNaturalDefense(damage_source)`（**无 bypass 门**）
		// ⇒ 凋灵的自然防御恒为 **4.0F**，与伤害来源是否穿甲无关。旧端口把它写成 `bypasses(source) ? 0.0F : 4.0F`
		// 是**多加了一道 canonical 没有的门**（穿甲伤害时少 4 点减伤）。
		if (entity instanceof net.minecraft.world.entity.boss.wither.WitherBoss) {
			return 4.0F;
		}

		// R196 tv.getNaturalDefense:227-228（女巫）= 魔法且间接 ? 10.0F : super（=0）。
		if (entity instanceof net.minecraft.world.entity.monster.Witch) {
			return magicAndIndirect(source) ? 10.0F : 0.0F;
		}

		// R196 tl.getNaturalDefense:20-21（岩浆怪）= bypass ? 0 : getSize() * 2.0F。
		if (entity instanceof net.minecraft.world.entity.monster.cubemob.MagmaCube cube) {
			return bypasses(source) ? 0.0F : cube.getSize() * 2.0F;
		}

		// R196 EntityLongdead.getNaturalDefense:43-45 = super + (bypass ? 0 : (isGuardian() ? 2 : 1))。
		// 端口 vanilla 骷髅 = R196 普通骷髅 {@code tr}（无该覆写 → 0）；亡骨为 MiteLongdead。
		if (entity instanceof MiteLongdeadGuardian) {
			return bypasses(source) ? 0.0F : 2.0F;
		}

		if (entity instanceof MiteLongdead) {
			return bypasses(source) ? 0.0F : 1.0F;
		}

		if (entity instanceof MiteEarthElemental) {
			return bypasses(source) ? 0.0F : 4.0F;
		}

		return 0.0F;
	}

	/** R196 {@code nb.bypassesMundaneArmor()}。 */
	private static boolean bypasses(DamageSource source) {
		return MiteArmorProtection.bypassesMundaneArmor(source);
	}

	/** nb:64-65/201-202 (magic aspect), nc:13-43/62-63: magic aspect AND distinct non-null responsible entity, excluding arrows/fireballs. */
	private static boolean magicAndIndirect(DamageSource source) {
		var direct = source.getDirectEntity();
		var responsible = source.getEntity();
		if (responsible == null || responsible == direct
				|| direct instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow
				|| direct instanceof net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile) {
			return false;
		}
		if (MiteDamageSources.hasMagicAspect(source)) {
			return true;
		}
		// nc:13-17: an ordinary uq throwable takes its own isMagical=false branch.
		if (direct instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile) {
			return false;
		}
		return responsible instanceof LivingEntity living && living.getMainHandItem().isEnchanted();
	}
}
