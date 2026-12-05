package com.mite.mixin;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.TimeCommand;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code av}（/time）：命令仍注册（权限 2，{@code av.a():9-11}），但执行体只回
 * {@code "Command 'time' not available"}（{@code av.b:19-22}）；补全 set/add、day/night（{@code av.a:25-29}）。
 *
 * <p>MITE 时间 = 世界总 tick（{@code abw.I()}，端口见 {@code MiteDimensionClockReadMixin}）；宿主 /time 只改天空时钟，
 * 会让天空与 MITE 昼夜脱节，故按 R196 禁用。
 */
@Mixin(TimeCommand.class)
public abstract class R196TimeCommandDisabledMixin {
	@Inject(method = "register", at = @At("HEAD"), cancellable = true)
	private static void mite$r196TimeNotAvailable(CommandDispatcher<CommandSourceStack> dispatcher,
			CommandBuildContext context, CallbackInfo ci) {
		dispatcher.register(Commands.literal("time").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.executes(R196TimeCommandDisabledMixin::mite$notAvailable)
				.then(Commands.argument("action", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(new String[] { "set", "add" }, b))
						.executes(R196TimeCommandDisabledMixin::mite$notAvailable)
						.then(Commands.argument("value", StringArgumentType.greedyString())
								.suggests((c, b) -> "set".equals(StringArgumentType.getString(c, "action"))
										? SharedSuggestionProvider.suggest(new String[] { "day", "night" }, b)
										: b.buildFuture())
								.executes(R196TimeCommandDisabledMixin::mite$notAvailable))));
		ci.cancel();
	}

	@Unique
	private static int mite$notAvailable(CommandContext<CommandSourceStack> context) {
		// av.b:21 a(sender, msg) = z.a → notifyAdmins：发给执行者并通知其他管理员。
		context.getSource().sendSuccess(() -> Component.literal("Command 'time' not available"), true);
		return 0;
	}
}
