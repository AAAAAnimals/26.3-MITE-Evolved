package com.mite.mixin;

import com.mite.content.MiteOoze;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 软泥怪（{@code EntityOoze}）撞墙攀爬。
 *
 * <p>canonical：{@code of:1772-1775} —— 移动后若 {@code this.G}（{@code isCollidedHorizontally}）
 * 且 {@code this.e()} 为真，则 {@code this.y = this.getClimbingSpeed()}；{@code EntityGelatinousCube
 * .getClimbingSpeed:451-453} = 常数 {@code 0.2F}；且仅 {@code EntityOoze.e():64-66} 覆写为
 * 网络数据位（{@code l_():69-73} 每 tick {@code setClimbing(this.G)}）⇒ 只有软泥怪撞墙时把下一 tick 的
 * 竖直速度设为 0.2（贴墙爬升）。基类凝胶方块 {@code e()} 仍仅阶梯（现代原生），不受影响。
 *
 * <p>现代 {@code LivingEntity.travel} 已内建阶梯攀爬但不含此「撞墙自动上浮」；本 mixin 于 {@code travel}
 * TAIL 复现（在移动之后设置 deltaMovement，对应 canonical 在 {@code this.d(x,y,z)} 之后设 {@code this.y}）。
 *
 * <p><b>登记（近似）</b>：canonical 的 {@code e()} 为上 tick 的网络标志（{@code G && G_prev}），
 * 端口用本 tick 的 {@code horizontalCollision}（差 1 tick）。
 */
@Mixin(LivingEntity.class)
public class R196OozeClimbMixin {
	@Inject(method = "handleRelativeFrictionAndCalculateMovement", at = @At("RETURN"), cancellable = true)
	private void mite$oozeClimb(Vec3 input, float friction,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Vec3> cir) {
		LivingEntity self = (LivingEntity) (Object) this;

		if (self instanceof MiteOoze && self.horizontalCollision && self.onClimbable()) {
			Vec3 delta = cir.getReturnValue();
			cir.setReturnValue(new Vec3(delta.x, (double)0.2F, delta.z)); // of:1772-1775, before gravity/drag
		}
	}
}
