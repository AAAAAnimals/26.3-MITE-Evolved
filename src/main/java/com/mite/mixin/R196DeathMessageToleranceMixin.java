package com.mite.mixin;

import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * <b>P0#5 H1（② 死亡消息 `death.attack.mob`）</b>：**不可解析的 holder 不得 throw** —— 降级 + 显式登记。
 *
 * <p><b>证据（C 的 r7 实测）</b>（`latest.log`）：
 * <pre>
 * io.netty.handler.codec.EncoderException: Failed to encode: Unregistered holder in
 *   ResourceKey[minecraft:root / minecraft:entity_type]: Direct{entity.minecraft.phantom}
 *   translation{key='death.attack.mob', ... entity.minecraft.phantom ...}
 * </pre>
 * ⇒ 死亡界面回落成「被不为人知的魔法杀死了」；**同根于** 被移除实体（phantom）出现在死亡消息组件里。
 *
 * <p><b>机制</b>：`CombatTracker.getDeathMessage:90-112` → `DamageSource.getLocalizedDeathMessage(victim):71-88`
 * 组装 `death.attack.<msgId>` 的组件参数（含**加害/直接实体**的名字）；被移除实体类型的引用使该组件**不可编码**（发客户端时崩）。
 *
 * <p><b>修法（通用）</b>：`getLocalizedDeathMessage` HEAD —— 若**加害者或直接实体的类型已不在注册表**（被移除）⇒
 * 直接返回**不含该实体引用**的兜底消息 `death.attack.generic`（= 原版最通用键，**不新造译文**，红线 2），
 * 并 **WARN 显式登记**（禁 throw / 禁静默吞）。
 */
@Mixin(DamageSource.class)
public abstract class R196DeathMessageToleranceMixin {
	@Unique
	private static final Logger MITE$LOGGER = LogUtils.getLogger();

	@Inject(method = "getLocalizedDeathMessage", at = @At("HEAD"), cancellable = true)
	private void mite$r196HolderSafeDeathMessage(LivingEntity victim, CallbackInfoReturnable<Component> cir) {
		DamageSource self = (DamageSource) (Object) this;

		if (!mite$typeUnregistered(self.getEntity()) && !mite$typeUnregistered(self.getDirectEntity())) {
			return;
		}

		MITE$LOGGER.warn("[MITE/P0H1] death message: attacker type unregistered ({}) - falling back to {}",
				mite$typeOf(self), "death.attack.generic");
		cir.setReturnValue(Component.translatable("death.attack.generic", victim.getDisplayName()));
	}

	/** 该实体（或 null）的 entity_type 是否已从注册表移除（= 不可解析 ⇒ 引用它会让消息组件不可编码）。 */
	@Unique
	private static boolean mite$typeUnregistered(Entity entity) {
		// Defaulted getKey falls back to pig even for an unregistered type.
		return entity != null && BuiltInRegistries.ENTITY_TYPE.getResourceKey(entity.getType()).isEmpty();
	}

	@Unique
	private static String mite$typeOf(DamageSource source) {
		Entity entity = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
		return entity == null ? "null" : entity.getType().toString();
	}
}
