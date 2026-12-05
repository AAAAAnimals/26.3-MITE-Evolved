package com.mite.client;

import com.mite.content.MiteCursePayload;
import com.mite.player.MitePlayerData;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** bcw:1320-1334: cursed/learned do not reset the realized/lifted notification counter. */
public final class MiteClientCurse {
	private static boolean cursed;
	private static int curseId;
	private static boolean known;
	private static int notifyCounter;
	private MiteClientCurse() { }

	public static void apply(MiteCursePayload payload) {
		Minecraft minecraft = Minecraft.getInstance();
		if (payload.event() == MiteCursePayload.LEARNED_FX) {
			if (minecraft.level != null) {
				Entity entity = minecraft.level.getEntity(payload.entityId());
				if (entity != null) learnedParticles(entity, entity == minecraft.player && minecraft.options.getCameraType().isFirstPerson() ? 20 : 10);
			}
			return;
		}
		switch (payload.event()) {
			case MiteCursePayload.CURSED -> { cursed = true; curseId = payload.curseId(); }
			case MiteCursePayload.REALIZED -> { cursed = true; curseId = payload.curseId(); notifyCounter = 100; }
			case MiteCursePayload.LEARNED -> known = true;
			case MiteCursePayload.LIFTED -> { cursed = false; curseId = 0; known = false; notifyCounter = 100; }
			default -> { return; }
		}
		if (minecraft.player != null) updatePlayer(minecraft.player);
	}

	private static void updatePlayer(Player player) {
		MitePlayerData data = (MitePlayerData) player;
		data.mite$setCursed(cursed); data.mite$setCurseId(curseId); data.mite$setCurseEffectKnown(known);
	}

	/** uf:2328-2330: client observes the effect immediately and reports only the learned signal. */
	public static void learnLocally(Player player) {
		if (player != Minecraft.getInstance().player) return;
		known = true;
		if (ClientPlayNetworking.canSend(MiteCursePayload.TYPE))
			ClientPlayNetworking.send(new MiteCursePayload(MiteCursePayload.LEARNED, 0));
	}

	/** nn:654-691/730-731: 3 entity nextFloat calls per particle, zero motion and zero Gaussian draws. */
	private static void learnedParticles(Entity entity, int count) {
		var random = entity.getRandom();
		float width = entity.getBbWidth(), height = entity.getBbHeight();
		for (int i = 0; i < count; i++) {
			entity.level().addParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0.0F, 0.0F, 0.0F),
					entity.getX() + random.nextFloat() * width * 2.0F - width,
					entity.getY() + random.nextFloat() * height,
					entity.getZ() + random.nextFloat() * width * 2.0F - width, 0.0, 0.0, 0.0);
		}
	}

	/** Compatibility Java entry; the shared receiver must use apply to preserve event identity. */
	public static void set(int id, boolean effectKnown) {
		apply(new MiteCursePayload(id, effectKnown));
		known = effectKnown;
		if (Minecraft.getInstance().player != null) updatePlayer(Minecraft.getInstance().player);
	}
	public static void tick() {
		if (notifyCounter > 0 && Minecraft.getInstance().gui.screen() == null) notifyCounter--;
	}
	public static boolean cursed() { return cursed; }
	public static int curseId() { return curseId; }
	public static boolean known() { return known; }
	public static int notifyCounter() { return notifyCounter; }
	public static void clear() { cursed = false; curseId = 0; known = false; notifyCounter = 0; }
}
