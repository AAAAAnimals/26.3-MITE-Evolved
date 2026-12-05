package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.MiteFrenzy;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 血月「疯狂」移动速度 ×1.2，落点是**现代唯一的移动速度写入口** {@link MoveControl#tick()} 的 MOVE_TO 分支。
 *
 * <p>canonical 全量写点（2026-10-27 逐处比对，见 W06 results-043）：
 * <pre>
 * pf.java:34-36   this.a.n(0.0F);                  // 先清零前向速度
 * pf.java:47-52   speed_boost = 1.0F; if (isFrenzied()) speed_boost *= 1.2F;
 *                 this.a.i((float)(this.e * this.a.a(tp.d).e() * speed_boost));   ← 唯一带加成的前向写
 * pf.java:44      if (var8 >= 2.5000003E-7F)        // 距离阈值，本类不动
 * pf.java:46      this.a.A = this.a(this.a.A, var10, 30.0F);                     // 转角 ±30°
 * on.java:201-204 this.bf = (float)this.a(tp.d).e(); if (isFrenzied()) this.bf *= 1.2F;  // 同一标量的另一写点
 * og.java:420-428 n(float) 直接写 bf；i(float) = super.i() + n(par1)             // 两写点落到同一个字段 bf
 * of.java:2074-2076 aiStep 先清 be/bf/bg；of.java:2141-2144 be*=0.98, bf*=0.98, bg*=0.9, 然后 e(be, bf) 施加移动
 * </pre>
 * 即 R196 的**前向速度只有一个标量**（{@code bf}），随机加成只会经 {@code pf:52} 的乘积进入；现代与之对应的
 * 唯一通道是 {@code Mob.setSpeed(...)}（{@code LivingEntity.java:2718-2722}），其输入乘积同形为
 * {@code speedModifier * getAttributeValue(MOVEMENT_SPEED)}（{@code MoveControl.java:97}），故本类按
 * {@code (float)(speedModifier * attr * 1.2F)} 重算并放行——乘积次序、强转位置与 canonical 完全一致。
 *
 * <p>**不加成的分支**：{@code MoveControl.java:58-83} 的 STRAFE 通道在 R196 的 {@code pf} 里没有对应写点
 * （1.6.4 的 EntityMoveHelper 只有 {@code a(double,double,double,double)} + {@code c()}，无 strafe 接口），
 * 故本类不拦 STRAFE——与 canonical 一致，不是漏项。
 *
 * <p>**未建模**（登记）：{@code pf:57-61} 的「炼药锅内 / 台阶高度」起跳局部判定（现代 {@code MoveControl.java:101-108}
 * 用 {@code maxUpStep}+方块碰撞形替代，属跳跃子系统的既有适配器）；{@code on.java:224-231} 的蜘蛛类爬壁分支与
 * {@code on.java:216-222} 的跳跃后置，不在本类对应面（各自审计编号处理）。
 *
 * <p>未游戏验证。
 */
@Mixin(MoveControl.class)
public abstract class BloodMoonSpeedMixin {
    @Shadow protected double speedModifier;

    @WrapOperation(method = "tick", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;setSpeed(F)V", ordinal = 1),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;setSpeed(F)V", ordinal = 2)
    }, require = 2)
    private void mite$frenziedMoveSpeed(Mob mob, float speed, Operation<Void> original) {
        if (MiteFrenzy.isFrenzied(mob)) {
            speed = (float) (this.speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.2F);
        }
        original.call(mob, speed);
    }
}
