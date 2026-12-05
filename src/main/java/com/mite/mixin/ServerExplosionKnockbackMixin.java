package com.mite.mixin;

import com.mite.content.MiteArmorProtection;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/**
 * R196 {@code aau.g}（Blast Protection）对**爆炸击退**的减幅。出处：{@code abr.java:172-184} 与
 * {@code abg.java:155-162}（{@code abg.a(nn entity, double knockback)}）：
 *
 * <pre>
 * var35 = (1.0 - dist) * exposure;          // 标量击退（∈[0,1]）
 * double var36 = abg.a(var32x, var35);      // 按爆炸防护降低标量
 * entity.x += dir_x * var36; ...            // 用降低后的标量 × 方向
 * // abr.java:187：同步给玩家的击退用**未降低的 var35**
 * abg.a(nn,double): level = aaw.a(aau.g.z, entity.ae()); if (level &gt; 0) v -= ls.c(v * (level * 0.15F));
 * </pre>
 *
 * <p>现代 {@code ServerExplosion.hurtEntities}（{@code ServerExplosion.java:187-204}）：
 * {@code direction = entityOrigin.subtract(center).normalize()}；
 * {@code knockbackPower = (1-dist)*exposure*knockbackMultiplier*(1-knockbackResistance)}；
 * {@code knockback = direction.scale(knockbackPower)}；{@code entity.pushFromExplosion(knockback)}；
 * 同 {@code knockback} 亦放入 {@code hitPlayers}。
 *
 * <p>为**在标量处**按原式运算而不从向量反推（避免 sqrt/舍入/符号变化）：
 * 先 {@code @Redirect} 捕获 {@code direction.scale(power)} 的**标量** {@code power} 与 {@code direction}，
 * 再于 {@code pushFromExplosion} 处用 R196 标量式重算并乘方向；{@code hitPlayers} 仍用原向量（对应 {@code abr:187}）。
 *
 * <p><b>范围限定（近似）</b>：本注入仅移植 {@code abg.a(nn,double)} 的**标量变换**。所捕获的“标量”是**现代
 * {@code ServerExplosion.java:198}** 的 {@code (1-dist)*exposure*knockbackMultiplier*(1-knockbackResistance)}，
 * **并非** R196 {@code abr:172} 的 {@code var35 = (1-dist)*exposure}：现代新增 {@code knockbackMultiplier} 与
 * {@code EXPLOSION_KNOCKBACK_RESISTANCE}，且方向/曝光/来源等亦未逐项还原（{@code abr:161-173}）。
 * 故**不可称爆炸全链等价**，仅关闭“已有标量的变换”这一点。
 *
 * <p>注意：合法等级 ≤4 且 {@code power ∈ [0,1]} 时 {@code ls.c(power*level*0.15F) == 0}，
 * 故 R196 该步对合法数值**不降低击退**（非肉眼可见效果，不为此改公式）。
 */
@Mixin(ServerExplosion.class)
public class ServerExplosionKnockbackMixin {
	@Unique
	private Vec3 mite$knockbackDirection;

	@Unique
	private double mite$knockbackPower;

	/** 捕获**现代**标量 {@code knockbackPower}（`ServerExplosion.java:198`）与单位方向（{@code hurtEntities} 内唯一的 {@code Vec3.scale(D)}）。 */
	@Redirect(method = "hurtEntities", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/phys/Vec3;scale(D)Lnet/minecraft/world/phys/Vec3;"))
	private Vec3 mite$captureKnockbackScalar(Vec3 direction, double power) {
		this.mite$knockbackDirection = direction;
		this.mite$knockbackPower = power;
		return direction.scale(power);
	}

	/**
	 * {@code pushFromExplosion} 的<b>唯一</b>申明者（2026-10-27 起）：曾与 {@code R196ExplosionMixin}
	 * 的同点 {@code @Redirect} 冲突（同注入点双裸 Redirect = 应用期失败），故本方升级为
	 * {@code @WrapOperation} 并统一分派——R196 分支委托其 {@code mite$r196ExplosionPush}
	 * （标量式 + ItemEntity 跳过 + 爆炸防护折减，{@code abr:179-184}/{@code abg:155-162}）；
	 * 非 R196 分支沿用本类 abg 标量缩减后经 {@code original.call} 回宿主。
	 * {@code hitPlayers} 仍用原向量（对应 {@code abr:187}），不受本注入影响。
	 */
	@WrapOperation(method = "hurtEntities", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;pushFromExplosion(Lnet/minecraft/world/phys/Vec3;)V"))
	private void mite$explosionKnockback(Entity entity, Vec3 knockback, Operation<Void> original) {
		if ((Object) this instanceof com.mite.content.MiteR196ExplosionPush r196) {
			r196.mite$r196ExplosionPush(entity, knockback);
			return;
		}

		Vec3 direction = this.mite$knockbackDirection;
		Vec3 result = knockback;

		if (direction != null && entity instanceof LivingEntity living) {
			int level = MiteArmorProtection.wornLevel(living, MiteArmorProtection.ProtectionType.EXPLOSION);

			if (level > 0) {
				// abg.java:155-162：v -= ls.c(v * (level * 0.15F))，再 × 方向（标量顺序，无 sqrt）。
				double power = this.mite$knockbackPower;
				double reduced = power - (double) MiteArmorProtection.lsC(power * (double) ((float) level * 0.15F));
				result = direction.scale(reduced);
			}
		}

		original.call(entity, result);
	}
}
