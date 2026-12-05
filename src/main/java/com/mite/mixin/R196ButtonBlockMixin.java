package com.mite.mixin;

import net.minecraft.world.level.block.ButtonBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 anf:31-33: both buttons have a 30 tick delay. Activation is inherited
 * from the host BlockSetType: wooden buttons accept arrows (arr:2-3), stone
 * buttons do not (aqr:2-3). The host also notifies the attached support block.
 */
@Mixin(ButtonBlock.class)
public abstract class R196ButtonBlockMixin {
	@Redirect(method = {"press", "checkPressed"}, at = @At(value = "FIELD",
			target = "Lnet/minecraft/world/level/block/ButtonBlock;ticksToStayPressed:I"))
	private int mite$r196PressedTicks(ButtonBlock self) {
		// canonical anf.java:31-33 恒 30。
		return 30;
	}
}
