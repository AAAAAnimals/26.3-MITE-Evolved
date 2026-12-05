package com.mite.mixin;

import com.mite.content.MiteInfernalCreeper;

import net.minecraft.world.entity.monster.Creeper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * R196 {@code EntityInfernalCreeper.java:4-6}：
 * <pre>
 *   this.a((float)(this.O * getScale()), this.P * getScale());   // 尺寸 = 普通苦力怕（getScale()=1.0F）
 *   this.bs *= 2.0F;                                            // 爆炸半径 ×2
 * </pre>
 * {@code tf.java:5} {@code bs = 1.0F} 是爆炸半径（{@code tf.java:101-102}：{@code bs*0.715F}/{@code bs*1.1F}），
 * 所以地狱爬行者相对普通爬行者只是**爆炸半径翻倍**，模型不变。
 *
 * <p>现代 {@code Creeper.explodeCreeper():231-234} = {@code explosionRadius * explosionMultiplier}
 * （{@code explosionRadius} 原版 3，对应 R196 {@code bs=1.0F}；{@code isPowered()} 的 ×2 在 R196 里同样存在），
 * 故此处只对 {@link MiteInfernalCreeper} 把半径再 ×2。
 */
@Mixin(Creeper.class)
public abstract class R196InfernalCreeperExplosionMixin {
	@ModifyArg(method = "explodeCreeper", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)V"), index = 4)
	private float mite$r196InfernalExplosionRadius(float radius) {
		if ((Object) this instanceof MiteInfernalCreeper) {
			return radius * 2.0F;
		}

		return radius;
	}
}
