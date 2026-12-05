package com.mite.mixin;

import com.mite.content.MiteContentRemoval;

import net.minecraft.server.Bootstrap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在 {@link Bootstrap#bootStrap()} 里、{@code BuiltInRegistries.bootStrap()}（冻结注册表）**之前**
 * 执行内容删除，保证此时原版方块/物品已全部注册且注册表尚未冻结。
 */
@Mixin(Bootstrap.class)
public class BootstrapMixin {
	@Inject(
			method = "bootStrap",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/core/registries/BuiltInRegistries;bootStrap()V")
	)
	private static void mite$removeContentBeforeFreeze(CallbackInfo ci) {
		MiteContentRemoval.apply();
		// Blocks' static initializer ran before pruning. Reset its state IDs before Fabric
		// starts tracking mod registrations at wrapStreams; remote clients independently
		// rebuild in the same order when the block registry is synced.
		com.mite.content.MiteBlockStateIds.rebuildAfterPruning();
	}
}
