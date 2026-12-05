package com.mite.client;

import com.mite.command.W01CommandSignalPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** R196 bln.muted is a process-wide switch; it does not change options or stop existing sources. */
public final class W01CommandSignalsClient {
	private static boolean muted;
	private W01CommandSignalsClient() { }
	public static boolean muted() { return muted; }
	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(W01CommandSignalPayload.TYPE, (payload, context) -> context.client().execute(() -> {
			var player = context.client().player;
			if (player == null) return;
			if (payload.signal() == W01CommandSignalPayload.SYNC_POS) {
				// R196 client positions are eye-origin; this payload already carries modern feet-origin.
				// nn.setPosition refuses position changes while in bed, but the acknowledgement still appears.
				if (!player.isSleeping()) player.setPos(payload.x(), payload.y(), payload.z());
				player.sendSystemMessage(Component.literal("Position synchronized with server"));
			} else if (payload.signal() == W01CommandSignalPayload.TOGGLE_MUTE) {
				muted = !muted;
				player.sendSystemMessage(Component.literal("Sound is now " + (muted ? "" : "un-") + "muted"));
			} else if (payload.signal() == W01CommandSignalPayload.LIST_COMMANDS) {
				String[][] entries = {
					{"chunks", "Shows the number of chunks loaded"},
					{"commands", "Lists all MITE commands"},
					{"day", "Shows the age of the world, in days"},
					{"ground", "Rescues player from bouncing between floor and ceiling bug"},
					{"load", "Shows the current processing load on the server"},
					{"mem", "Shows the amount of memory the server is currently using as well as the total amount that has been allocated to the JVM"},
					{"rendering", "Shows the current rendering scheme"},
					{"skills", "Lists all available skills if professions are enabled"},
					{"stats", "Writes character stats to plain text file"},
					{"syncpos", "Syncs player's position on client exactly with position on server"},
					{"tournament", "Shows the tournament objective, if applicable"},
					{"version", "Shows the release number of MITE you are playing"},
					{"versions", "Shows the range of releases the current world has been played with"},
					{"villages", "Shows prerequisites for unlocking villages"},
					{"xp", "Shows how many experience points you have"}
				};
				for (String[] entry : entries) player.sendSystemMessage(Component.literal("/" + entry[0])
						.append(Component.literal(" " + entry[1]).withStyle(ChatFormatting.GRAY)));
			}
		}));
	}
}
