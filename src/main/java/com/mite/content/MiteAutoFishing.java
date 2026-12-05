package com.mite.content;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.FishingHook;

/** Server-authoritative auto-fishing toggle and bite handler. */
public final class MiteAutoFishing {
	private static final Set<UUID> ENABLED = new HashSet<>();

	private MiteAutoFishing() {}

	public static void initialize() {
		ServerPlayNetworking.registerGlobalReceiver(MiteAutoFishingPayload.TYPE,
				(payload, context) -> toggle(context.player()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ENABLED.remove(handler.getPlayer().getUUID()));
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				UUID id = player.getUUID();
				if (ENABLED.contains(id) && (player.fishing == null || rodHand(player) == null)) {
					ENABLED.remove(id);
					player.sendOverlayMessage(Component.literal("鱼钩或鱼竿已失效，自动钓鱼已关闭"));
				}
			}
		});
	}

	private static void toggle(ServerPlayer player) {
		UUID id = player.getUUID();
		if (ENABLED.remove(id)) {
			player.sendOverlayMessage(Component.literal("自动钓鱼已关闭"));
			return;
		}

		InteractionHand hand = rodHand(player);
		if (hand == null) return;
		if (player.fishing == null) {
			ItemStack rod = player.getItemInHand(hand);
			player.gameMode.useItem(player, player.level(), rod, hand);
			if (player.fishing == null) {
				player.sendOverlayMessage(Component.literal("当前无法抛竿，自动钓鱼未开启"));
				return;
			}
		}

		ENABLED.add(id);
		player.sendOverlayMessage(Component.literal("自动钓鱼已开启"));
	}

	/** Called from the fishing-hook server tick after the native/MITE water stage. */
	public static void onHookTick(FishingHook hook, int nibble) {
		if (hook.level().isClientSide()) return;
		if (!(hook.getPlayerOwner() instanceof ServerPlayer player) || player.fishing != hook
				|| !MiteAutoFishingPolicy.shouldRetrieve(isEnabled(player), nibble)) return;

		InteractionHand hand = rodHand(player);
		if (hand == null) {
			ENABLED.remove(player.getUUID());
			return;
		}

		ItemStack rod = player.getItemInHand(hand);
		InteractionResult result = player.gameMode.useItem(player, player.level(), rod, hand);
		if (!result.consumesAction() || player.fishing != null || !hook.isRemoved()) return;

		ItemStack remainingRod = player.getItemInHand(hand);
		if (remainingRod.getItem() instanceof FishingRodItem) {
			player.gameMode.useItem(player, player.level(), remainingRod, hand);
		} else {
			ENABLED.remove(player.getUUID());
			player.sendOverlayMessage(Component.literal("鱼竿已损坏，自动钓鱼已关闭"));
		}
	}

	private static boolean isEnabled(ServerPlayer player) {
		return player != null && ENABLED.contains(player.getUUID());
	}

	private static InteractionHand rodHand(ServerPlayer player) {
		if (player.getMainHandItem().getItem() instanceof FishingRodItem) return InteractionHand.MAIN_HAND;
		if (player.getOffhandItem().getItem() instanceof FishingRodItem) return InteractionHand.OFF_HAND;
		return null;
	}
}
