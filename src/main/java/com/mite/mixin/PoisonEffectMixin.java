package com.mite.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 中毒效果（{@code ni.u = new ni(19, true, 5149489).b("potion.poison")}）与 26.3 的两处偏差校正。
 *
 * <ul>
 *   <li><b>间隔</b>：R196 {@code ni.getEffectInterval:129-130} = {@code 100 >> amplifier}，
 *       {@code ni.a(int,int):147-148} = {@code par1 % interval == 0}，且 {@code :143} 夹 {@code interval < 1 ? 1 : interval}；
 *       26.3 {@code PoisonMobEffect.shouldApplyEffectTickThisTick:23-26} = {@code 25 >> amplifier} ⇒ **现代快 4 倍**。</li>
 *   <li><b>生命门</b>：R196 {@code ni.performEffect:83-84} = {@code attackEntityFrom(new Damage(nb.poison, 1.0F))}，
 *       **无**「生命 &gt; 1 才扣」门 ⇒ 毒可致死；26.3 {@code PoisonMobEffect:15-17} 有 {@code mob.getHealth() > 1.0F} 门 ⇒ **永不死于毒**。</li>
 * </ul>
 *
 * <p>伤害值1.0F使用独立mite:poison，保持nb.poison的unblockable及非magic身份。
 * 直接提交独立 mite:poison source，避免把现代 MAGIC 身份用于相位蛛闪避判定。仅服务端执行。未游戏验证。
 */
@Mixin(targets = "net.minecraft.world.effect.PoisonMobEffect")
public class PoisonEffectMixin {
	@Inject(method = "shouldApplyEffectTickThisTick", at = @At("HEAD"), cancellable = true)
	private void mite$poisonInterval(int tickCount, int amplification, CallbackInfoReturnable<Boolean> cir) {
		// R196 getEffectInterval:129-130/143 = max(100 >> amplifier, 1)；a():147-148 = par1 % interval == 0。
		int interval = 100 >> amplification;
		cir.setReturnValue(interval <= 0 || tickCount % interval == 0);
	}

	@Inject(method = "applyEffectTick", at = @At("HEAD"), cancellable = true)
	private void mite$poisonTick(ServerLevel level, LivingEntity mob, int amplification,
			CallbackInfoReturnable<Boolean> cir) {
		// R196 ni:83-84：attackEntityFrom(new Damage(nb.poison, 1.0F))，**去**现代 health>1.0F 门（可致死）。
		mob.hurtServer(level, com.mite.content.MiteDamageSources.poison(level), 1.0F);
		cir.setReturnValue(true);
	}
}
