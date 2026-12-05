package com.mite.content;

import com.mite.player.MitePlayerData;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** tv:323-343, js:1635-1730 and uf:2308-2342, backed by shared WorldInfoShared curse entries. */
public final class MiteCurses {
	private MiteCurses() { }
	private static Consumer<Player> clientLearnHandler = player -> { };
	public static void setClientLearnHandler(Consumer<Player> handler) { clientLearnHandler = handler; }
	public static void learnClientEffect(Player player) { clientLearnHandler.accept(player); }

	public static void witchCurse(ServerPlayer player, Entity witch, int witchSeed) {
		if (!(witch instanceof LivingEntity living) || living.getHealth() <= 0.0F) return;
		MitePlayerData data = (MitePlayerData) player;
		MiteCurseWorldState state = MiteCurseWorldState.of(player.level());
		String username = player.getGameProfile().name();
		if (data.mite$isCursed() || state.pending(username)) return;
		int hash = 0;
		for (int i = 0; i < username.length(); i++) hash += username.charAt(i) * i;
		MiteCurse curse = MiteCurse.getRandomCurse(new Random((long) (witchSeed + hash)));
		// js.addCurse repeats the alive/cursed/pending gates AFTER curse selection.
		if (!(living.getHealth() <= 0.0F) && !data.mite$isCursed() && !state.pending(username)) {
			state.add(new MiteCurseWorldState.Entry(username, witch.getUUID(), curse.id,
					player.level().getGameTime() + 6000L, false, false));
		}
	}

	/** js:177: called at the world tick's curse-check phase, before sleep/time/entity ticks. */
	public static void checkLevel(ServerLevel level) {
		for (ServerPlayer player : level.players()) tick(player);
	}

	/** js:1692-1730: every pass reconstructs player mirrors from the FIRST matching table entry. */
	public static void tick(ServerPlayer player) {
		MitePlayerData data = (MitePlayerData) player;
		boolean wasCursed = data.mite$isCursed(), knewEffect = data.mite$isCurseEffectKnown();
		data.mite$setCursed(false); data.mite$setCurseId(0); data.mite$setCurseEffectKnown(false);
		MiteCurseWorldState state = MiteCurseWorldState.of(player.level());
		MiteCurseWorldState.Entry entry = state.forUsername(player.getGameProfile().name());
		if (entry != null) {
			if (entry.realized) {
				data.mite$setCursed(true); data.mite$setCurseId(entry.id);
				if (!wasCursed) ServerPlayNetworking.send(player, new MiteCursePayload(MiteCursePayload.CURSED, entry.id));
				data.mite$setCurseEffectKnown(entry.known);
				if (entry.known && !knewEffect) {
					ServerPlayNetworking.send(player, new MiteCursePayload(MiteCursePayload.LEARNED, 0));
					if (!entry.effectLearned) {
						MiteCursePayload fx = new MiteCursePayload(MiteCursePayload.LEARNED_FX, 0, false, player.getId());
						for (ServerPlayer watcher : PlayerLookup.tracking(player)) ServerPlayNetworking.send(watcher, fx);
						ServerPlayNetworking.send(player, fx);
						entry.effectLearned = true;
					}
				}
			} else if (entry.realizeAt <= player.level().getGameTime()) {
				data.mite$setCursed(true); data.mite$setCurseId(entry.id);
				ServerPlayNetworking.send(player, new MiteCursePayload(MiteCursePayload.REALIZED, entry.id));
				entry.realized = true; state.setDirty();
				onCurseRealized(player, MiteCurse.byId(entry.id));
			}
		}
		if (!data.mite$isCursed() && wasCursed)
			ServerPlayNetworking.send(player, new MiteCursePayload(MiteCursePayload.LIFTED, 0));
	}

	/** uf:2339-2342/ud:709-720: boots-to-head armor removal learns only if something was dropped. */
	private static void onCurseRealized(ServerPlayer player, MiteCurse curse) {
		if (curse != MiteCurse.CANNOT_WEAR_ARMOR) return;
		boolean dropped = false;
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD}) {
			ItemStack stack = player.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				dropCanonicalItem(player, stack.copy());
				player.setItemSlot(slot, ItemStack.EMPTY); dropped = true;
			}
		}
		if (dropped) learnCurseEffect(player);
	}

	/**
	 * uf.dropPlayerItemWithNoTrajectory: eyeY-0.3, zero velocity, pickup delay 40, age -18000 and dropped-by-player attribution.
	 * This must not go through the host drop path, which randomises the trajectory and uses the default delay.
	 */
	static ItemEntity dropCanonicalItem(ServerPlayer player, ItemStack stack) {
		ServerLevel level = player.level();
		ItemEntity item = new ItemEntity(level, player.getX(),
				player.getEyeY() - 0.3F, player.getZ(), stack);
		item.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		item.setPickUpDelay(40); // uf:846 dropPlayerItemWithNoTrajectory
		((com.mite.mixin.ItemEntityAgeAccessor) (Object) item).mite$setAge(-18000); // ss.a = -18000 (nn:1944)
		item.setThrower(player); // dropped_by_player (nn:1945)
		level.addFreshEntity(item); // nn:1948
		if (!player.fireImmune() && player.isOnFire()) { // nn:1949 af() = canCatchFire() && (d > 0 || f(0))
			item.setRemainingFireTicks(player.getRandom().nextInt(7) + 2); // ss.d(int) (nn:1950)
		}
		return item;
	}

	/** Death removes pending AND realized entries, including offline and other-dimension usernames. */
	public static void removeForWitch(ServerLevel level, UUID witch) {
		if (witch != null) MiteCurseWorldState.of(level).removeWitch(witch);
	}
	public static void removeForPlayer(ServerPlayer player) {
		MiteCurseWorldState.of(player.level()).removePlayer(player.getGameProfile().name());
	}

	/** uf:2332 changes the table; js.checkCurses emits the learned signal on its next pass. */
	public static void learnCurseEffect(ServerPlayer player) {
		MitePlayerData data = (MitePlayerData) player;
		if (!data.mite$isCursed() || data.mite$getCurseId() == 0) return;
		markKnown(player);
	}
	/** ka:1066-1067 C2S curse_effect_learned. */
	public static void markKnown(ServerPlayer player) {
		MiteCurseWorldState state = MiteCurseWorldState.of(player.level());
		MiteCurseWorldState.Entry entry = state.forUsername(player.getGameProfile().name());
		if (entry != null) { entry.known = true; state.setDirty(); }
	}
}
