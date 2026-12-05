package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.EnderEyeItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A502: canonical xp.tryInsertEyeIntoFrame:90-98 directly writes portal blocks
 * with metadata 0, flags 2. It does not first issue a block-destruction request.
 * Skip only that extra modern call; useOn's following portal write remains intact.
 * ABI: child-A502-ABI.json, useOn offset 186, Level.destroyBlock(...), result POP.
 * Offline fixture preparation does not establish Mixin transformation or game use.
 */
@Mixin(EnderEyeItem.class)
public abstract class R196EnderEyePortalReplaceMixin {
	@Redirect(
			method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"),
			require = 1, allow = 1)
	private boolean mite$r196SkipPortalClearBreak(Level level, BlockPos pos,
			boolean dropResources, Entity breaker) {
		return false;
	}
}
