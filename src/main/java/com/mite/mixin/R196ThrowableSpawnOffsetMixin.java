package com.mite.mixin;

import com.mite.content.MiteR196Projectile;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 工单 #40：R196 投掷物**生成点偏移**（canonical {@code uq.uq(world, owner):33-37}）。
 *
 * <pre>
 * this.b(owner.u, owner.v + owner.f(), owner.w, owner.A, owner.B);   // setLocationAndAngles
 * this.u = this.u - ls.b(this.A / 180.0F * (float)Math.PI) * 0.16F;  // ls.b = cos（见下）
 * this.v -= 0.1F;
 * this.w = this.w - ls.a(this.A / 180.0F * (float)Math.PI) * 0.16F;  // ls.a = sin
 * </pre>
 *
 * <p><b>ls.a/ls.b 映射证据</b>：{@code ls.a(float)} = 正弦表 `a[(int)(par0*10430.378F)&65535]`、{@code ls.b(float)}
 * = `a[(int)(par0*10430.378F+16384)&65535]`（`ls.java:6-11`，表 `a[i]=sin(i*2π/65536)`，`ls.java:321-325`）；
 * 交叉验证 {@code of.j(1.0F)}（getLookVec，{@code of.java:2246-2251}）在 `ls.a=sin, ls.b=cos` 下恰为
 * 标准视线 `(-sin(yaw)cos(pitch), -sin(pitch), cos(yaw)cos(pitch))` ⇒ **ls.a=sin、ls.b=cos**。
 * ⇒ 偏移为 `u -= cos(yaw)*0.16`、`w -= sin(yaw)*0.16`（即沿视线**垂直**方向侧移 0.16，MITE 原样）。
 *
 * <p>现代 {@code ThrowableItemProjectile.java:33-35} 只设 `(owner.getX(), owner.getEyeY()-0.1F, owner.getZ())`
 * （`v -= 0.1` 已由现代表达）⇒ 本 mixin 补 `u/w` 侧移。仅对实现 {@link MiteR196Projectile} 者生效。
 */
@Mixin(ThrowableItemProjectile.class)
public abstract class R196ThrowableSpawnOffsetMixin {
	@Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("RETURN"))
	private void mite$r196SpawnOffset(EntityType<?> type, LivingEntity owner, Level level, ItemStack itemStack,
			CallbackInfo ci) {
		if (!((Object) this instanceof MiteR196Projectile)) {
			return;
		}

		ThrowableItemProjectile self = (ThrowableItemProjectile) (Object) this;
		double yawRad = (double) owner.getYRot() / 180.0 * Math.PI;
		self.setPos(self.getX() - Math.cos(yawRad) * 0.16, self.getY(), self.getZ() - Math.sin(yawRad) * 0.16);
	}
}
