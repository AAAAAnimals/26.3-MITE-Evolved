package com.mite.mixin;

import com.mite.command.W01CanonicalCommands;
import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** aa.executeCommand precedes command dispatch; EnumCommand alone ignores case. */
@Mixin(Commands.class)
public class W01CommandInputMixin {
	@Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
	private void mite$r196Commands(ParseResults<CommandSourceStack> parsed, String input, CallbackInfo ci) {
		if (W01CanonicalCommands.execute(parsed.getContext().getSource(), input)) ci.cancel();
	}
}
