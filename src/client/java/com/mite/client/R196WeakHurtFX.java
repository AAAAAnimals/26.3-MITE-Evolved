package com.mite.client;

import com.mite.content.R196WeakHurtPayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;

/** of:1394-1401: no hurtTime refresh, no client sound, no client RNG draw. */
public final class R196WeakHurtFX {
	private R196WeakHurtFX() { }
	public static void receive(R196WeakHurtPayload payload, ClientLevel level) {
		if (level != null && level.getEntity(payload.entityId()) instanceof LivingEntity target) {
			target.walkAnimation.setSpeed(1.5F);
			target.damageCooldownTime = 20;
			int oldHurtTime = target.hurtTime, oldHurtDuration = target.hurtDuration;
			target.animateHurt(0.0F);
			target.hurtTime = oldHurtTime;
			target.hurtDuration = oldHurtDuration;
		}
	}
}
