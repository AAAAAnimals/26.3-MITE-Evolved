package com.mite.client;

import com.mite.content.MiteParticles;
import com.mite.content.W01EndermanTrailPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** bcw.handleBlockFX:1713-1734; world RNG stays on the client and each original packet is consumed separately. */
public final class W01EndermanTrailClient {
	private W01EndermanTrailClient() { }
	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(W01EndermanTrailPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
			var world = context.client().level;
			if (world == null) return;
			double destinationX = payload.destinationX(), destinationY = payload.destinationY(), destinationZ = payload.destinationZ();
			double dx = payload.x() - destinationX, dy = payload.y() - destinationY, dz = payload.z() - destinationZ;
			for (int i = 0; i < payload.count(); i++) {
				double fraction = world.getRandom().nextDouble();
				float motionX = (world.getRandom().nextFloat() - 0.5F) * 0.2F;
				float motionY = (world.getRandom().nextFloat() - 0.5F) * 0.2F;
				float motionZ = (world.getRandom().nextFloat() - 0.5F) * 0.2F;
				double x = destinationX + dx * fraction + (world.getRandom().nextDouble() - 0.5) * 1.0 + 0.5;
				double y = destinationY + dy * fraction + world.getRandom().nextDouble() * 1.0 - 0.5;
				double z = destinationZ + dz * fraction + (world.getRandom().nextDouble() - 0.5) * 1.0 + 0.5;
				// Existing R196 bej(type=0) factory/resources; its documented constructor-RNG residual remains separate.
				world.addParticle(MiteParticles.UNDERWORLD_PORTAL, x, y, z, motionX, motionY, motionZ);
			}
		}));
	}
}
