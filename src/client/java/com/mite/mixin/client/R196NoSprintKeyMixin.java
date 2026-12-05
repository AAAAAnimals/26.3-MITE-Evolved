package com.mite.mixin.client;

import java.util.Arrays;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 2026-11-12 用户裁决「疾跑改成 R196 设定」：R196 按键表 {@code aul.java:57-73} 只有
 * forward/left/back/right/jump/inventory/drop/chat/sneak/attack/use/playerlist/pickItem/command
 * + MITE 的 toggleRun/zoom/redrawChunks，<b>没有疾跑键</b>（起跑只有双击 W 或 toggleRun，见 bex:126）。
 *
 * <p>本 mixin 在 {@code Options.load()} 之前把宿主 {@code keySprint} 从按键表中移除
 * （控制设置界面不再显示，也不读写 options.txt 的 key_key.sprint）；
 * 其输入值由 {@link R196NoSprintKeyInputMixin} 恒置 false，宿主 aiStep 的 sprint 分支也已被
 * {@link R196LocalSprintMixin} 整体替换为 bex:111-141。
 */
@Mixin(Options.class)
public abstract class R196NoSprintKeyMixin {
	@Shadow @Final @Mutable public KeyMapping[] keyMappings;
	@Shadow @Final public KeyMapping keySprint;

	@Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;load()V"))
	private void mite$dropHostSprintKey(CallbackInfo ci) {
		KeyMapping sprint = this.keySprint;
		this.keyMappings = Arrays.stream(this.keyMappings).filter(k -> k != sprint).toArray(KeyMapping[]::new);
	}
}
