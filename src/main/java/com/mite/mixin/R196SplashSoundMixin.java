package com.mite.mixin;

import com.mite.content.MiteSounds;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 入液溅落音（canonical {@code bcw:1825-1831}，客户端 {@code EnumEntityFX.splash} 分支）：
 * <pre>
 * float volume = ls.a(x*x*0.2F + y*y + z*z*0.2F) * 0.2F;   // ls.a = sqrt(double)→float；含「运动模长」
 * if (volume > 1.0F) volume = 1.0F;
 * if (entity instanceof ss) volume *= 0.5F;                 // ss = EntityItem（nt:150 a(ss.class,"Item",1)）
 * else if (entity instanceof sr) volume *= 2.0F;            // sr = EntityFallingSand（nt:165 a(sr.class,"FallingSand",21)）
 * float pitch = 1.0F + (world_rand.nextFloat() - world_rand.nextFloat()) * 0.4F;
 * world.a(posX, center_pos_y, posZ, entity instanceof sr ? "imported.liquid.block_splash" : "liquid.splash",
 *         volume, pitch, false);
 * </pre>
 *
 * <p>端口：现代 {@code Entity.doWaterSplashEffect()} 在**两个**调用点播原版音
 * （{@code this.playSound(this.getSwimSplashSound()/getSwimHighSpeedSplashSound(), volume, pitch)}，
 * 体积 {@code 0.2F/0.9F}、音高 {@code 1.0F + sqrt(运动)}—— **把运动模长放进音高**，与 R196 放进音量不同）。
 * ⇒ 本 mixin 用 {@code @Redirect} 接管这两个 {@code Entity.playSound(SoundEvent,float,float)} 调用点
 * （显式描述符 + {@code ordinal} 钉死，防歧义 —— 见 {@code MiteChestRendererMixin} 的 GATE 2 教训），
 * **按 R196 公式**重算事件/音量/音高：**下落方块**（{@code sr} = {@code EntityFallingSand}，{@code nt:165}）
 * ⇒ {@code mite:liquid.block_splash} 且音量 ×2；**物品**（{@code ss} = {@code EntityItem}，{@code nt:150}）
 * ⇒ 原版音 ×0.5；其余（含经验球 {@code oa}/"XPOrb"）⇒ 原版音（R196 {@code liquid.splash} = 现代
 * {@code SoundEvents.GENERIC_SPLASH}）。
 *
 * <p><b>登记</b>：① 现代 `getSwimHighSpeedSplashSound()` 的「高速变体」在 R196 **不存在**（R196 只有单一
 * {@code liquid.splash}）⇒ 两个调用点统一按 R196 处理（含玩家/船的现代专属溅音不再出现）；② R196 音高用**客户端**
 * 世界随机，端口在 `doWaterSplashEffect` 的两侧各自取 `level().getRandom()`（服务端广播时以服务端随机为准）；
 * ③ 音源位置：R196 用 FX 包携带的位置，端口用实体当前位置。
 * 新增 mixin ⇒ 已登记启动期实测欠账。**未游戏验证。**
 */
@Mixin(Entity.class)
public class R196SplashSoundMixin {
	/** 第一个溅落音调用点（低速分支）。 */
	@Redirect(method = "doWaterSplashEffect", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V", ordinal = 0))
	private void mite$splashSoundLow(Entity self, SoundEvent vanillaEvent, float vanillaVolume, float vanillaPitch) {
		mite$r196SplashSound(self);
	}

	/** 第二个溅落音调用点（高速分支）。 */
	@Redirect(method = "doWaterSplashEffect", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V", ordinal = 1))
	private void mite$splashSoundHigh(Entity self, SoundEvent vanillaEvent, float vanillaVolume, float vanillaPitch) {
		mite$r196SplashSound(self);
	}

	/** canonical {@code bcw:1826-1831}：音量 = clamp(sqrt(x²*0.2+y²+z²*0.2)*0.2, ≤1)（下落方块 ×2、物品 ×0.5）；音高 = 1±0.4 随机。 */
	private void mite$r196SplashSound(Entity self) {
		Vec3 motion = self.getDeltaMovement();
		float volume = (float) Math.sqrt(motion.x * motion.x * 0.2F + motion.y * motion.y + motion.z * motion.z * 0.2F)
				* 0.2F;

		if (volume > 1.0F) {
			volume = 1.0F;
		}

		SoundEvent event = SoundEvents.GENERIC_SPLASH;

		if (self instanceof FallingBlockEntity) {       // sr = EntityFallingSand（nt:165）
			event = MiteSounds.LIQUID_BLOCK_SPLASH;
			volume *= 2.0F;
		} else if (self instanceof ItemEntity) {        // ss = EntityItem（nt:150）
			volume *= 0.5F;
		}

		float pitch = 1.0F + (self.level().getRandom().nextFloat() - self.level().getRandom().nextFloat()) * 0.4F;
		self.playSound(event, volume, pitch);
	}
}
