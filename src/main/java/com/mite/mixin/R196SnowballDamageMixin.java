package com.mite.mixin;

import com.mite.content.MiteEarthElemental;
import com.mite.content.MiteFireElemental;
import com.mite.content.MiteNetherspawn;
import com.mite.content.R196SnowballGate;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 雪球命中伤害与熄火/淬火效果（{@code up.onImpact:16-38}）。
 *
 * <pre>
 * if (entity_hit instanceof td /*Blaze*&#47; || entity_hit instanceof EntityFireElemental) {
 *     damage = 3.0F; entity_hit.causeQuenchEffect();
 * } else if (!(entity_hit instanceof tl /*LavaSlime*&#47;) &amp;&amp; !(entity_hit instanceof EntityNetherspawn)) {
 *     damage = 1.0F;
 * } else {
 *     damage = 2.0F; entity_hit.causeQuenchEffect();
 * }
 * entity_hit.attackEntityFrom(new Damage(nb.a(this, this.h()), damage));
 * if (entity_hit.af()) {                       // 着火
 *     entity_hit.causeQuenchEffect();
 *     if (Math.random() &lt; 0.5) entity_hit.B();  // 熄火
 * } else if (entity_hit instanceof EntityEarthElemental) {
 *     if (elemental.isMagma()) elemental.convertToNormal(true);
 * }
 * </pre>
 *
 * <p>现代 {@code Snowball.onHitEntity} 为 {@code entity instanceof Blaze ? 3 : 0}（其余生物无伤害）——
 * 本 mixin 在 {@code Entity.hurt} 处替换为 R196 数值。
 *
 * <p><b>登记（未完成）</b>：{@code causeQuenchEffect()} 的 {@code steam_with_hiss} 粒子/音效未接；
 * R196 的 {@code Math.random()}（{@code java.util.Random}）按原样使用，不占用世界随机源。
 */
@Mixin(Snowball.class)
public class R196SnowballDamageMixin {
	@Redirect(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
	private void mite$r196SnowballHurt(Entity entity, DamageSource source, float vanillaDamage) {
		// R196 of:704：`damage.isSnowball() && damage.wasCausedByPlayer() && !canTakeDamageFromPlayerThrownSnowballs()`
		// → 仅跳过伤害，击退仍执行（A-411 由 LivingEntity 受击窗口截断健康写入）。

        float damage;
        if (entity instanceof Blaze || entity instanceof MiteFireElemental) {
            damage = 3.0F;
            mite$quench(entity);
        } else if (!(entity instanceof MagmaCube) && !(entity instanceof MiteNetherspawn)) {
            damage = 1.0F;
        } else {
            damage = 2.0F;
            mite$quench(entity);
        }
        // A-411, R196 of.java:687-705: the player-snowball gate returns only after the knockback attempt.
        // Always enter hurt with the real amount; the living window zeroes the health write for ineligible targets.
        entity.hurt(source, damage);

		// R196 up.onImpact:16-38：熄火/岩浆土元素淬火在**伤害门之外**仍执行（`entity.af()` 分支 / 土元素分支）。
        if (entity.isOnFire()) {
            mite$quench(entity);
            if (Math.random() < 0.5) entity.clearFire();
        } else if (entity instanceof MiteEarthElemental elemental && elemental.isMagma()) {
            elemental.convertToNormal(true);
        }
	}

    @org.spongepowered.asm.mixin.Unique
    private static void mite$quench(Entity entity) {
        if (entity.level() instanceof net.minecraft.server.level.ServerLevel level)
            com.mite.content.MiteEntityFX.steamWithHiss(level, entity);
    }

	/** 名单见 {@link R196SnowballGate}。 */
	@SuppressWarnings("unused")
	private static boolean mite$canTakePlayerSnowball(Entity entity) {
		return R196SnowballGate.canTakePlayerSnowball(entity);
	}
}
