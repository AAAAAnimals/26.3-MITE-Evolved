package com.mite.mixin;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 访问 {@code LivingEntity.getHurtSound(DamageSource)}（26.3 为 {@code protected}；R196 {@code of.aO()} 的端口等价）。
 *
 * <p>用于 R196 {@code og.makeLivingSound():127-133} 的受惊分支（把环境音换成受伤音）。挂 accessor/invoker 在**声明类**
 * {@code LivingEntity} 上（与端口既有 `MobXpRewardAccessor`/`ProjectileWeaponItemShootInvoker` 同法），
 * 避免在 {@code Mob} 子 mixin 上对继承方法用 `@Shadow`。
 */
@Mixin(LivingEntity.class)
public interface LivingEntitySoundInvoker {
	@Invoker("getHurtSound")
	SoundEvent mite$invokeGetHurtSound(DamageSource source);
}
