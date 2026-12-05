package com.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.Lifecycle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldCallback;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.OptionalLong;

/**
 * User-selected creation defaults; saved worlds retain their original settings.
 *
 * <p>The GETSTATIC of {@code WorldPresets.NORMAL} is wrapped with MixinExtras {@code @WrapOperation}: the handler
 * receives the wrapped operation first and then the enclosing method params, which is unambiguous (a plain
 * {@code @Redirect} on a static field is the shape that crashed the second live launch). The world is still created
 * with the LARGE_BIOMES preset the chairman asked for.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldDefaultsMixin {
	@Shadow @Final private WorldCreationUiState uiState;
	@Shadow private boolean recreated;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void mite$defaultHard(Minecraft minecraft, Runnable onClose, WorldCreationContext settings,
			Optional<ResourceKey<WorldPreset>> preset, OptionalLong seed, CreateWorldCallback callback, CallbackInfo ci) {
		// createFromExisting explicitly restores the source world's difficulty after construction.
		this.uiState.setDifficulty(Difficulty.HARD);
	}

	@ModifyReturnValue(method = "createLevelSettings", at = @At("RETURN"))
	private LevelSettings mite$lockNewHardWorld(LevelSettings settings) {
		return !this.recreated && settings.difficultySettings().difficulty() == Difficulty.HARD
				? settings.withDifficultyLock(true) : settings;
	}

	@WrapOperation(method = "openFresh(Lnet/minecraft/client/Minecraft;Ljava/lang/Runnable;Lnet/minecraft/client/gui/screens/worldselection/CreateWorldCallback;)V",
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/levelgen/presets/WorldPresets;NORMAL:Lnet/minecraft/resources/ResourceKey;"))
	private static ResourceKey<WorldPreset> mite$defaultLargeBiomes(Operation<ResourceKey<WorldPreset>> original,
			Minecraft minecraft, Runnable task, CreateWorldCallback callback) {
		return WorldPresets.LARGE_BIOMES;
	}

	@Redirect(method = "onCreate", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/worldselection/WorldOpenFlows;confirmWorldCreation(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/screens/worldselection/CreateWorldScreen;Lcom/mojang/serialization/Lifecycle;Ljava/lang/Runnable;Z)V"))
	private void mite$createWithoutExperimentalPrompt(Minecraft minecraft, CreateWorldScreen screen,
			Lifecycle lifecycle, Runnable createWorld, boolean skipConfirmation) {
		createWorld.run();
	}
}
