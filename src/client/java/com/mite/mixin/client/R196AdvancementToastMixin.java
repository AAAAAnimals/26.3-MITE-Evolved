package com.mite.mixin.client;

import net.minecraft.client.gui.components.toasts.AdvancementToast;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * canonical R196 {@code Achievement.get}（成就提示）固定停留 <b>3000 毫秒</b>；
 * 现代 {@link AdvancementToast#update} 用 {@code fullyVisibleForMs >= 5000.0 * multiplier} 判定隐藏，
 * 且叠加 {@code ToastManager.getNotificationDisplayTimeMultiplier()}。
 *
 * <p>R196 无“提示时长倍率”概念，故这里只把常量 5000.0 改成 3000.0（保留倍率因子，无倍率时=3s）。</p>
 */
@Mixin(AdvancementToast.class)
public class R196AdvancementToastMixin {
	@ModifyConstant(method = "update", constant = @Constant(doubleValue = 5000.0), require = 1)
	private double mite$toastDisplayMs(double original) {
		return 3000.0;
	}
}
