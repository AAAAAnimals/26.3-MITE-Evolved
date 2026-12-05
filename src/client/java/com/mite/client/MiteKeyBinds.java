package com.mite.client;

import com.mite.content.MiteCurse;
import com.mite.player.MitePlayerData;
import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * R196 aul:71-73 / atv:1575-1585: Tab toggles running and R rebuilds chunk renderers.
 *
 * <p>Tab clicks are consumed before entity update through Minecraft.handleKeybinds.
 * R keeps its existing END_CLIENT_TICK rendering phase. This class owns only bdc's
 * run_toggled_on; bex's decreasing e7 start window and f600 duration belong to each
 * LocalPlayer through R196LocalSprintMixin. Releasing W does not clear e.
 *
 * <p>bdc:468-485: toggling off first calls setSprinting(false), then flips the toggle;
 * both enabling and querying the toggle learn cannot_run and reset it if necessary.
 * nn.ai() is sprinting; bex.ah() is effective sneak. bex.t's 1.22 belongs to FOV and
 * is not another movement-speed multiplier. Sprint start and stop remain separate.
 */
public final class MiteKeyBinds {
	/** R196 {@code aul.java:71} {@code key.toggleRun:15}（LWJGL 15 = TAB）。 */
	public static final KeyMapping KEY_TOGGLE_RUN =
			new KeyMapping("key.toggleRun", InputConstants.KEY_TAB, KeyMapping.Category.MOVEMENT);

	/** R196 {@code aul.java:73} {@code key.redrawChunks:19}（LWJGL 19 = R）。 */
	public static final KeyMapping KEY_REDRAW_CHUNKS =
			new KeyMapping("key.redrawChunks", InputConstants.KEY_R, KeyMapping.Category.MISC);

	/** R196 {@code bdc.java:23} {@code private boolean run_toggled_on} — 单一状态源（客户端）。 */
	private static boolean runToggledOn;

	private MiteKeyBinds() {
	}

	public static boolean isRunToggledOn() {
		return runToggledOn;
	}

	public static void init() {
		KeyMappingHelper.registerKeyMapping(KEY_TOGGLE_RUN);
		KeyMappingHelper.registerKeyMapping(KEY_REDRAW_CHUNKS);
		ClientTickEvents.END_CLIENT_TICK.register(MiteKeyBinds::redrawChunks);
		// canonical：状态属于「本地玩家的连接」⇒ 断开即复位（与 MiteZoom 同约定）
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			runToggledOn = false;
		});
	}

	/** canonical {@code bdc.java:468-477} / {@code bdc.java:479-486}（含 cannot_run 复位）。 */
	public static boolean isRunToggledOn(Player player) {
		if (runToggledOn && player != null && ((MitePlayerData) player).mite$hasCurse(MiteCurse.CANNOT_RUN, true)) {
			runToggledOn = false;
		}

		return runToggledOn;
	}

	/** Keep the R renderer rebuild at its existing END_CLIENT_TICK phase. */
	private static void redrawChunks(Minecraft minecraft) {
		while (KEY_REDRAW_CHUNKS.consumeClick()) minecraft.levelExtractor.allChanged();
	}

	/** atv:1583-1585: called from Minecraft.handleKeybinds before entity update. */
	public static void consumeKeyClicks(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		while (KEY_TOGGLE_RUN.consumeClick()) toggleRun(player);
	}

	/** canonical {@code bdc.java:468-477}：{@code toggleRun(player)}。 */
	private static void toggleRun(LocalPlayer player) {
		if (player == null) return;
		if (runToggledOn) {
			player.setSprinting(false);
		}

		runToggledOn = !runToggledOn;
		if (runToggledOn && player != null && ((MitePlayerData) player).mite$hasCurse(MiteCurse.CANNOT_RUN, true)) {
			runToggledOn = false;
		}
	}
}
