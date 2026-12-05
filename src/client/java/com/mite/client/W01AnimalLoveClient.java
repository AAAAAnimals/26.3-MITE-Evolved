package com.mite.client;

import com.mite.content.W01AnimalLovePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.animal.Animal;

/** bcw:804-807: restore the received remaining count; Animal.aiStep owns the existing heart cadence. */
public final class W01AnimalLoveClient {
	private W01AnimalLoveClient() { }
	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(W01AnimalLovePayload.TYPE, (payload, context) -> context.client().execute(() -> {
			var level = context.client().level;
			if (level != null && level.getEntity(payload.entityId()) instanceof Animal animal) animal.setInLoveTime(payload.remaining());
		}));
	}
}
