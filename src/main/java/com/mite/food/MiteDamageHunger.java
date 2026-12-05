package com.mite.food;

import com.mite.player.MitePlayerData;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;

/**
 * canonical {@code jv.onEntityDamaged:963-968}：玩家**实际损失生命**时执行
 * {@code addHungerServerSide(damage_source.f())}（调用点 {@code of:748-753}，条件 {@code result.entityLostHealth()}）。
 *
 * <p>{@code nb.f():109-111} 返回字段 {@code r}（{@code nb:30} 默认 **0.3F**）；
 * {@code setDamageBypassesMundaneArmor():129-133} 将其置 0，而 {@code setUnblockable():135-138}、
 * {@code setAbsolute():140-143}、{@code l():150-155}（inFire/onFire/fireball）、
 * {@code setLavaDamage():166-170}（lava）、{@code setHandDamage():176-180} 均经此前置 0。
 * ⇒ **非「无视凡俗护甲」且非火焰**的伤害源消耗 0.3；其余为 0。
 *
 * <p>现代映射：{@code DamageTypeTags.BYPASSES_ARMOR}（in_wall/cramming/drown/starve/fall/generic/
 * wither/magic/indirect_magic/out_of_world/on_fire/…）+ {@code DamageTypeTags.IS_FIRE}
 * （in_fire/on_fire/lava/hot_floor/campfire/fireball）⇒ 0。
 *
 * <p><b>注意</b>：canonical **不**乘 {@code aaw.getEnduranceModifier}（与攻击/跳跃消耗不同），
 * 故这里直接调 {@code addHunger} 而**不复用** {@link MiteActivityHunger#add}。
 */
public final class MiteDamageHunger {
	private MiteDamageHunger() {
	}

	/** canonical {@code nb.f()}：默认 0.3F；无视凡俗护甲（含火焰）类为 0。 */
	public static float hungerCost(DamageSource source) {
		return source.is(DamageTypeTags.BYPASSES_ARMOR) || source.is(DamageTypeTags.IS_FIRE) ? 0.0F : 0.3F;
	}

	/** canonical {@code jv:965}：仅实际损失生命后调用；上限/同步由 {@link MiteFoodStats} 承担。 */
	public static void onDamaged(ServerPlayer player, DamageSource source) {
		float cost = hungerCost(source);
		if (cost <= 0.0F) return;
		if (!(player.getFoodData() instanceof MiteFoodData food) || !(player instanceof MitePlayerData)) return;
		food.mite$stats().addHunger(cost);
	}
}
