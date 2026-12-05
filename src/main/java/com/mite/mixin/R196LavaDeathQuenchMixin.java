package com.mite.mixin;

import com.mite.content.MiteLavaDeathQuench;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NF-016：canonical {@code nn.spentTickInLava():279-285} —— 被岩浆伤害打死时
 * {@code canDouseFire() ⇒ causeQuenchEffect()}，随后 {@code entityFX(burned_up_in_lava)}。
 *
 * <p>注入点：{@code LivingEntity.die(DamageSource)}（{@code LivingEntity.java:1458}）的 <b>HEAD</b>。
 * canonical 的这段在 {@code spentTickInLava()} 内、紧跟 {@code :278 A()}（岩浆伤害）之后，
 * 且只在「本次岩浆伤害把 {@code M} 置真」时执行（{@code :277 if (!this.M)} + {@code :279 if (this.M ...)}）；
 * 端口把「本次死亡由岩浆伤害造成」表达为 {@code source.is(DamageTypes.LAVA)} 并在 {@code die} 入口判定，
 * 与「死亡时恰好站在岩浆里」区分开（后者在 canonical 里不出 FX）。门与副作用全在
 * {@link MiteLavaDeathQuench#onDeathInLava(LivingEntity, DamageSource)}。
 *
 * <p>只做视觉与一次性蒸汽：<b>不加伤害、不改死亡流程、不清火刻</b>。与 {@link R196ExtinguishAllFireMixin}
 * （NF-012/NF-015，处理活着时的灭火）无交集，也不触碰 {@code remainingFireTicks % 20}（{@code nb.b}）那段。
 *
 * <p><b>需要主窗在 {@code mite.mixins.json} 登记本类（注册不由本窗口做）。</b>
 */
@Mixin(LivingEntity.class)
public abstract class R196LavaDeathQuenchMixin {

	@Inject(method = "die", at = @At("HEAD"))
	private void mite$lavaDeathQuench(DamageSource source, CallbackInfo ci) {
		MiteLavaDeathQuench.onDeathInLava((LivingEntity) (Object) this, source);
	}
}
