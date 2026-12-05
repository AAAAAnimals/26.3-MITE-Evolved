package com.mite.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Witch;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code tv:86-88} {@code getSoundVolume(String sound)} = {@code sound.equals("imported.mob.witch.cackle") ? 0.6F : 0.2F}
 * ⇒ 女巫除 cackle 外的音效音量固定 {@code 0.2F}（hurt/death 亦如此）。
 *
 * <p>端口：26.3 {@code getSoundVolume()} **仅在 {@code LivingEntity} 声明**（{@code javap} 自证：Raider /
 * AbstractIllager / Monster / Mob 均未覆写）⇒ 注入 {@code LivingEntity} 并以 {@code instanceof Witch} 限定。
 * {@code cackle} 的 0.6F 属远距音链（未接，见 {@code tasks/b-roll12-sound-batch-open.md} §3.1）。
 *
 * <p>新增 mixin ⇒ 已登记启动期实测欠账。**未游戏验证。**
 */
@Mixin(LivingEntity.class)
public class R196WitchVolumeMixin {
	@Inject(method = "getSoundVolume", at = @At("HEAD"), cancellable = true)
	private void mite$witchSoundVolume(CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof Witch) {
			cir.setReturnValue(0.2F);
		}
	}
}
