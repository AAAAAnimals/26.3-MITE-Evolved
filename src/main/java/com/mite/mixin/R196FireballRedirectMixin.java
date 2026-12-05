package com.mite.mixin;

import com.mite.content.MiteR196Projectile;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 工单 #40：R196 火球**打击回弹**（canonical {@code uj.attackEntityFrom:241-263}）。
 *
 * <pre>
 * EntityDamageResult result = super.attackEntityFrom(damage);
 * if (result != null &amp;&amp; !result.entityWasDestroyed()) {
 *    nn responsible = damage.getResponsibleEntity();
 *    if (responsible instanceof of) {
 *       atc look = responsible.aa();          // 攻击者视线
 *       this.x = look.c; this.y = look.d; this.z = look.e;   // 速度 = 视线
 *       this.b = this.x * 0.1; this.c = ...; this.d = ...;   // 加速度 = 视线 × 0.1
 *       this.a = (of)responsible;             // 所有者改为攻击者
 *       this.K(); result.setEntityWasAffected();
 *       sendPacket(fireball_reversal, …)
 *    }
 * }
 * </pre>
 *
 * <p>现代 {@code Projectile.deflect}（被 {@code hitTargetOrDeflectSelf} 调用，`ProjectileDeflection.REVERSE`）只把速度
 * **反向**并保留原所有者；本 mixin 在 {@code deflect} TAIL 处对实现 {@link MiteR196Projectile} 的**火球**
 * （{@code AbstractHurtingProjectile}）复刻 R196：速度 = 攻击者视线、存储加速度 = 视线×0.1、所有者 = 攻击者。
 *
 * <p><b>登记（适配）**：① R196 触发于 `attackEntityFrom`（任意来自生物的伤害），端口以现代「deflect 通路」触发
 * （等价当前唯一路径）；② R196 的 `K()`（更新同步）与 `fireball_reversal` 包（客户端 FX）以现代 deflect 表现近似；
 * ③ 仅服务端执行（现代 `deflect` 本身服务端生效）。
 */
@Mixin(Projectile.class)
public abstract class R196FireballRedirectMixin {
	@Inject(method = "deflect(Lnet/minecraft/world/entity/projectile/ProjectileDeflection;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/EntityReference;ZLnet/minecraft/world/phys/Vec3;)Z",
			at = @At("TAIL"))
	private void mite$r196FireballRedirect(ProjectileDeflection deflection, Entity deflectingEntity,
			EntityReference<Entity> newOwner, boolean byAttack, Vec3 power, CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof MiteR196Projectile projectile)
				|| !((Object) this instanceof AbstractHurtingProjectile fireball)
				|| !(deflectingEntity instanceof LivingEntity attacker)
				|| fireball.level().isClientSide()) {
			return;
		}

		Vec3 look = attacker.getViewVector(1.0F);
		fireball.setDeltaMovement(look);
		projectile.mite$setR196Acceleration(look.scale(0.1));
		fireball.setOwner(attacker);
	}
}
