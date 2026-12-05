package com.mite.mixin;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 uf.q:1242-1248 preserves critical/enchantment callbacks without attack sounds.
 * The base uf callbacks are empty, but jv:1501-1507 sends animation packets and
 * bex:324-331 emits critical particles; dynamic dispatch must be retained.
 */
@Mixin(Player.class)
public class R196AttackSoundMixin {
	/** Keep the canonical callbacks while suppressing modern attacker sounds. */
	@Inject(method = "attackVisualEffects(Lnet/minecraft/world/entity/Entity;ZZZZF)V",
			at = @At("HEAD"), cancellable = true)
	private void mite$r196NoAttackVisualEffects(Entity target, boolean critical, boolean sweep,
			boolean fullStrength, boolean stab, float magicBoost, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (critical) self.crit(target);
		if (magicBoost > 0.0F) self.magicCrit(target);
		ci.cancel();
	}

	/** {@code Player.attack} 未命中分支的 {@code PLAYER_ATTACK_NODAMAGE}：R196 无攻击者侧音效。 */
	@Redirect(method = "attack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;playServerSideSound(Lnet/minecraft/sounds/SoundEvent;)V"))
	private void mite$r196NoNoDamageSound(Player self, SoundEvent sound) {
		// R196 攻击者侧无音效
	}
}
