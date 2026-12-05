package com.mite.mixin;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.DifficultyCommand;
import net.minecraft.world.Difficulty;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DifficultyCommand.class)
public abstract class R196DifficultyCommandLockMixin {
	@Unique private static final SimpleCommandExceptionType MITE_DIFFICULTY_LOCKED = new SimpleCommandExceptionType(
			Component.translatable("options.worldOptions.difficulty.disabled.locked.tooltip"));

	// Vanilla /difficulty <mode> bypasses the lock; the read-only command remains available.
	@Inject(method = "setDifficulty", at = @At("HEAD"))
	private static void mite$rejectLockedChange(CommandSourceStack source, Difficulty difficulty,
			CallbackInfoReturnable<Integer> cir) throws CommandSyntaxException {
		if (source.getServer().getWorldData().isDifficultyLocked()) {
			throw MITE_DIFFICULTY_LOCKED.create();
		}
	}
}
