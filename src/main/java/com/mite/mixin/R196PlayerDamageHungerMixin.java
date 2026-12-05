package com.mite.mixin;

import com.mite.food.MiteDamageHunger;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code jv.onEntityDamaged:963-968}（玩家受伤消耗 {@code damage_source.f()}）。
 *
 * <p>调用条件 {@code of:751-753}：{@code if (result.entityLostHealth())} ⇒ **只在实际损失生命时**触发。
 * 现代等价：{@code Player.hurtServer:671-702} 返回真且生命值下降（吸收之心全额吸收时生命不减 ⇒ 不触发，
 * 与 canonical 一致）。
 */
@Mixin(Player.class)
public abstract class R196PlayerDamageHungerMixin {
	@Unique
	private float mite$healthBeforeDamageHunger;

	@Inject(method = "hurtServer", at = @At("HEAD"))
	private void mite$recordHealth(ServerLevel level, DamageSource source, float damage,
			CallbackInfoReturnable<Boolean> cir) {
		this.mite$healthBeforeDamageHunger = ((Player) (Object) this).getHealth();
	}

	@Inject(method = "hurtServer", at = @At("RETURN"))
	private void mite$damageHunger(ServerLevel level, DamageSource source, float damage,
			CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ()) {
			return;
		}
		Player self = (Player) (Object) this;
		if (self.getHealth() >= this.mite$healthBeforeDamageHunger) {
			return; // canonical of:751 result.entityLostHealth()
		}
		if (self instanceof ServerPlayer serverPlayer) {
			MiteDamageHunger.onDamaged(serverPlayer, source);
		}
	}
}
