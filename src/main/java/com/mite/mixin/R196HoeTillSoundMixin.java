package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.BlockTransformer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * canonical {@code yb.tryTillSoil:65} 的翻土音效音高适配。
 *
 * <p>canonical：{@code world.playSoundAtBlock(x, y, z, aqz.aF.cS.e(), (aqz.aF.cS.c() + 1.0F) / 2.0F, aqz.aF.cS.d() * 0.8F)}
 * ⇒ 音名 {@code "step.gravel"}（{@code aqz.aF.cS} = {@code aqz.java:11} 的 {@code ard("gravel", 1.0F, 1.0F)}，
 * 经 {@code aqz.java:100} 绑到农田；{@code ard.e():24-26} 加前缀 {@code "step."}）、音量 {@code (1.0+1.0)/2 = 1.0F}、
 * 音高 {@code 1.0*0.8 = 0.8F}（{@code ard.c():12-14} / {@code ard.d():16-18}）。
 *
 * <p>26.3 的翻土音效由数据驱动 {@code BlockTransformer.TransformBlock} 的 {@code BlockTransformData.sound}
 * 承载（{@code block_transformer/hoe.json} 声明的 sound 事件），而 {@code BlockTransformer.transformBlock:99}
 * 固定以 {@code 1.0F, 1.0F} 播放（{@code BlockTransformData} 无音高字段）⇒ 音名可数据声明、**音高不可**。
 * 本 mixin 仅对 {@code hoe.json} 声明的那一个音效（{@code minecraft:block.gravel.step}）把音高改成 canonical 的 0.8F，
 * 其余 transformer 的音效原样透传（端口其它 transformer 不使用 gravel step）。
 */
@Mixin(BlockTransformer.class)
public class R196HoeTillSoundMixin {
	@WrapOperation(
			method = "transformBlock",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
	private void mite$r196TillSoundPitch(Level level, Entity except, BlockPos pos, SoundEvent sound, SoundSource source,
			float volume, float pitch, Operation<Void> original) {
		if (sound == SoundEvents.GRAVEL_STEP) {
			// yb:65：音量 (c()+1)/2 = 1.0F、音高 d()*0.8 = 0.8F。
			original.call(level, except, pos, sound, source, 1.0F, 0.8F);
			return;
		}

		original.call(level, except, pos, sound, source, volume, pitch);
	}
}
