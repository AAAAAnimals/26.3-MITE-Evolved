package com.mite.mixin;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.animal.squid.Squid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 鱿鱼三类音全部为 {@code null}（SF-0064，canonical `sc.java:30-48`：三个 getter 均 {@code return null;}）
 * ⇒ 环境音、受伤音、死亡音都不广播；现代 {@code Squid.java:69-94} 返回 SQUID 事件。
 *
 * <p>注意 R196 侧 {@code makeSound(null)} 仍会先求 pitch（`of.java:2452-2458`）——端口保留现代调用路径，
 * 仅把返回值置空，等价于“无事件广播”。
 */
@Mixin(Squid.class)
public class R196SquidSoundsMixin {
	@Inject(method = "getAmbientSound", at = @At("HEAD"), cancellable = true)
	private void mite$noAmbientSound(CallbackInfoReturnable<SoundEvent> cir) {
		cir.setReturnValue(null);
	}

	@Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
	private void mite$noHurtSound(net.minecraft.world.damagesource.DamageSource source, CallbackInfoReturnable<SoundEvent> cir) {
		cir.setReturnValue(null);
	}

	@Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
	private void mite$noDeathSound(CallbackInfoReturnable<SoundEvent> cir) {
		cir.setReturnValue(null);
	}
}