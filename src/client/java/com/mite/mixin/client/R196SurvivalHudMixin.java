package com.mite.mixin.client;

import com.mite.client.MiteSurvivalHud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.util.RandomSource;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 让 R196 生存状态行成为**唯一绘制者**（统筹「唯一绘制所有者」硬要求）。
 *
 * <p>1. {@code Hud.extractPlayerHealth:771-822}（现代 armor→hearts→food→air）整体替换为
 * {@link MiteSurvivalHud}（canonical {@code avj.a(int,int):653-846}）；
 * 该方法只在 {@code gameMode.canHurtPlayer()} 为真时被调用，与 R196 {@code avj:141} 的 {@code c.b()} 门一致。
 *
 * <p>2. {@code Hud.extractVehicleHealth:1002-1033} 在**同一 R196 接管条件**（生存）下被取消，
 * 否则骑乘生命会被画两遍（R196 的骑乘心已并入第 1 步）。
 * 非生存时不取消，交给现代链（与 R196 只在 {@code c.b()} 时画坐骑生命一致）。
 */
@Mixin(Hud.class)
public class R196SurvivalHudMixin {
	@Shadow @Final private Minecraft minecraft;
	@Shadow @Final private RandomSource random;
	@Shadow private int tickCount;

	@Inject(method = "extractPlayerHealth", at = @At("HEAD"), cancellable = true)
	private void mite$extractSurvivalRow(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		MiteSurvivalHud.extract(graphics, this.minecraft, this.tickCount, this.random);
		ci.cancel();
	}

	@Inject(method = "extractVehicleHealth", at = @At("HEAD"), cancellable = true)
	private void mite$suppressDuplicateVehicleHealth(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (this.minecraft.gameMode != null && this.minecraft.gameMode.canHurtPlayer()) {
			ci.cancel();
		}
	}
}
