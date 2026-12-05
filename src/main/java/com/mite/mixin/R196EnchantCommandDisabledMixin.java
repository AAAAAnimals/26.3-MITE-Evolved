package com.mite.mixin;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.EnchantCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R196 ah:6-27: permission and player completion remain, but execution never enchants. */
@Mixin(EnchantCommand.class)
public class R196EnchantCommandDisabledMixin {
    @Inject(method = "register", at = @At("HEAD"), cancellable = true, require = 1)
    private static void mite$registerDisabledEnchant(CommandDispatcher<CommandSourceStack> dispatcher,
            CommandBuildContext context, CallbackInfo ci) {
        dispatcher.register(Commands.literal("enchant").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(R196EnchantCommandDisabledMixin::mite$notAvailable)
                .then(Commands.argument("unused", StringArgumentType.greedyString())
                        .suggests((c, b) -> b.getRemaining().indexOf(' ') < 0
                                ? SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b)
                                : b.buildFuture())
                        .executes(R196EnchantCommandDisabledMixin::mite$notAvailable)));
        ci.cancel();
    }

    @Unique
    private static int mite$notAvailable(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() -> Component.literal("Command 'enchant' not available"), true);
        return 0;
    }
}
