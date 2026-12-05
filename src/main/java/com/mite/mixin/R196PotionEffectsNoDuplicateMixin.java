package com.mite.mixin;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.PotionContents;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 修「药水说明重复」：{@link com.mite.content.MitePotions#createStack} 与酿造台 mixin 为了让现代酿造配方能匹配，
 * 同时写入了 {@code potion} holder **和** 完整的 R196 效果表（{@code custom_effects}，canonical {@code zp.b} 解码）。
 * 26.3 {@code PotionContents.getAllEffects/forEachEffect}（PotionContents.java:92-112）会把两者**拼接**，
 * 于是说明里每条效果出现两次、饮用时也施加两次。
 *
 * <p>R196 {@code yp.c(ye)}（药水效果表）只有一份由 subtype 解码的列表 ⇒ 当 {@code custom_effects} 非空时，
 * 它即是完整的 R196 效果表，{@code potion} holder 仅作配方/名称标签，不再贡献效果。
 */
@Mixin(PotionContents.class)
public abstract class R196PotionEffectsNoDuplicateMixin {
	@Inject(method = "getAllEffects", at = @At("HEAD"), cancellable = true)
	private void mite$r196CustomEffectsOnly(CallbackInfoReturnable<Iterable<MobEffectInstance>> cir) {
		List<MobEffectInstance> custom = ((PotionContents) (Object) this).customEffects();

		if (!custom.isEmpty()) {
			cir.setReturnValue(custom);
		}
	}

	@Inject(method = "forEachEffect", at = @At("HEAD"), cancellable = true)
	private void mite$r196ForEachCustomOnly(Consumer<MobEffectInstance> consumer, float durationScale,
			CallbackInfo ci) {
		List<MobEffectInstance> custom = ((PotionContents) (Object) this).customEffects();

		if (!custom.isEmpty()) {
			for (MobEffectInstance effect : custom) {
				consumer.accept(effect.withScaledDuration(durationScale));
			}

			ci.cancel();
		}
	}
}
