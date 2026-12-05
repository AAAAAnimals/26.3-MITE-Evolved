package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mite.content.R196WeakStrike;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/** uf:2743/of:687-698: preserve the entire attack; only the recipient's living helper branches. */
@Mixin(Player.class)
public class PlayerStarvingAttackMixin {
	/** Player overrides actuallyHurt: its health write never reaches LivingEntity's producer. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "actuallyHurt",
			at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
	private void mite$actualPlayerHealthWrite(Player player, float health, Operation<Void> original) {
		var invocation = com.mite.content.R196DamageResults.currentFor(player);
		float before = player.getHealth();
		original.call(player, health);
		if (invocation != null) com.mite.content.R196DamageResults.healthWritten(invocation, before, player.getHealth());
	}

	@WrapMethod(method = "attack")
	private void mite$weakStrikeScope(Entity target, Operation<Void> original) {
		R196WeakStrike.Frame previous = R196WeakStrike.enter((Player) (Object) this, target);
		try { original.call(target); }
		finally { R196WeakStrike.restore(previous); }
	}
}
