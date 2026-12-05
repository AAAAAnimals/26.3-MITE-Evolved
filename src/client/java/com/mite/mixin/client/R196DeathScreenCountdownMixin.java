package com.mite.mixin.client;

import com.mite.client.MiteRespawnCountdownClient;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.validation.ContentValidationException;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 avc:9-92. */
@Mixin(DeathScreen.class)
public abstract class R196DeathScreenCountdownMixin extends Screen {
	@Shadow @Final private boolean hardcore;
	@Shadow @Final private List<Button> exitButtons;
	@Shadow private int delayTicker;
	@Unique private boolean mite$respawnRequested;

	protected R196DeathScreenCountdownMixin(Component title) { super(title); }

	@Invoker("exitToTitleScreen")
	protected abstract void mite$exitToTitleScreen();

	@Inject(method = "<init>", at = @At("RETURN"))
	private void mite$resetCountdown(CallbackInfo ci) {
		MiteRespawnCountdownClient.countdown = -1;
	}

	@Inject(method = "init", at = @At("HEAD"), cancellable = true)
	private void mite$buildButtons(CallbackInfo ci) {
		this.exitButtons.clear();
		int x = this.width / 2 - 100;
		int y = this.height / 4;
		if (!this.hardcore) {
			this.exitButtons.add(this.addRenderableWidget(Button.builder(Component.translatable("deathScreen.respawn"), button -> {
				this.mite$requestRespawn();
				button.active = false;
			}).bounds(x, y + 72, 200, 20).build()));
		}
		boolean local = this.minecraft.getSingleplayerServer() != null;
		String label = !this.hardcore ? "deathScreen.titleScreen"
				: local ? "deathScreen.deleteWorld" : "deathScreen.leaveServer";
		this.exitButtons.add(this.addRenderableWidget(Button.builder(Component.translatable(label), button -> {
			if (this.hardcore && local) {
				this.mite$deleteHardcoreWorld();
			} else if (this.hardcore) {
				this.minecraft.player.respawn(); // avc:41; the server disconnects the dead guest.
				button.active = false;
			} else {
				this.mite$exitToTitleScreen();
			}
		}).bounds(x, y + 96, 200, 20).build()));
		for (Button button : this.exitButtons) button.active = this.delayTicker >= 20;
		ci.cancel();
	}

	@Unique
	private void mite$deleteHardcoreWorld() {
		var server = this.minecraft.getSingleplayerServer();
		if (server == null || !server.isHardcore()) return;
		var source = this.minecraft.getLevelSource();
		Path world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
		Path saves = source.getBaseDir().toAbsolutePath().normalize();
		if (!saves.equals(world.getParent()) || Files.isSymbolicLink(world)) return;
		String id = world.getFileName().toString();
		this.mite$exitToTitleScreen(); // Wait for the integrated server to release its lock.
		try (var access = source.validateAndCreateAccess(id)) {
			access.deleteLevel();
		} catch (IOException | ContentValidationException e) {
			SystemToast.onWorldDeleteFailure(this.minecraft, id);
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void mite$autoRespawn(CallbackInfo ci) {
		// avc:65 invokes the button action, not its renderer, even during the initial click delay.
		if (!this.hardcore && MiteRespawnCountdownClient.countdown == 0) {
			this.mite$requestRespawn();
		}
	}

	@Unique
	private void mite$requestRespawn() {
		if (!this.mite$respawnRequested && this.minecraft.player != null) {
			this.mite$respawnRequested = true;
			this.minecraft.player.respawn();
		}
	}

	@Inject(method = "visitText", at = @At("HEAD"), cancellable = true)
	private void mite$replaceDeathText(ActiveTextCollector output, CallbackInfo ci) {
		var normal = output.defaultParameters();
		int center = this.width / 2;
		output.defaultParameters(normal.withScale(2.0F));
		output.accept(TextAlignment.CENTER, center / 2, 30, this.getTitle());
		output.defaultParameters(normal);
		int countdown = MiteRespawnCountdownClient.countdown;
		if (this.hardcore) {
			output.accept(TextAlignment.CENTER, center, 144, Component.translatable("deathScreen.hardcoreInfo"));
		} else if (countdown > 0) {
			output.accept(TextAlignment.CENTER, center, 100, Component.translatable("deathScreen.respawnCountdown").append(" ")
					.append(Component.literal(Integer.toString(countdown)).withStyle(ChatFormatting.YELLOW)));
		}
		ci.cancel();
	}
}
