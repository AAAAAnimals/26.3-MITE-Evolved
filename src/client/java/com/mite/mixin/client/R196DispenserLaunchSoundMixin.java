package com.mite.mixin.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelEventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A-186：R196 的 dispenser 发射事件 1002 播其资源包 {@code random.bow}（音量 1、pitch 1.2）。
 *
 * <p>canonical 链：{@code gl.java:19-22} 发 {@code levelEvent(1002)} → {@code bfl.java:2240-2242}
 * case 1002 走 {@code SoundPoolEntry} 的 {@code random.bow}（R196 包内 {@code sounds.json:1329-1333}
 * 指向 OGG SHA-1 {@code 87edc11141fb5a045f2ed830b545aaa73f96ee99}）。
 *
 * <p>26.3 同事件播 {@code SoundEvents.DISPENSER_LAUNCH}（{@code LevelEventHandler.java:95-97}），
 * 其采样是原版 {@code random/bow.ogg}（SHA-1 {@code 4a6c47aa4f8c2cfe3237b250ed19b8714d611fd2}），
 * 与 R196 采样不同 ⇒ 静态音色不同。端口已把 R196 采样放进 {@code assets/mite_w06/sounds/random/bow.ogg}
 * 并注册为 {@code mite_w06:random.bow}（{@code assets/mite_w06/sounds.json:2-6}），但原版 1002 分支不引用它。
 *
 * <p>因此只接管 1002 这一支：改播 {@code mite_w06:random.bow}，音量 1.0、pitch 1.2，音源 {@code BLOCKS}
 * （与 canonical {@code bfl:2240-2242} 及现代同类分支一致），其余事件全部放行。
 */
@Mixin(LevelEventHandler.class)
public class R196DispenserLaunchSoundMixin {
	@Shadow
	private ClientLevel level;

	private static final SoundEvent MITE_R196_BOW = SoundEvent.createVariableRangeEvent(
			Identifier.fromNamespaceAndPath("mite_w06", "random.bow"));

	@Inject(method = "levelEvent", at = @At("HEAD"), cancellable = true)
	private void mite$r196DispenserLaunchSound(int eventType, BlockPos pos, int data, CallbackInfo ci) {
		if (eventType != 1002) {
			return;
		}

		this.level.playLocalSound(pos, MITE_R196_BOW, SoundSource.BLOCKS, 1.0F, 1.2F, false);
		ci.cancel();
	}
}
