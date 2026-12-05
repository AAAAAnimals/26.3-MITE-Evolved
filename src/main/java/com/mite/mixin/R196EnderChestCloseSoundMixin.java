package com.mite.mixin;

import com.mite.content.MiteSounds;
import net.minecraft.sounds.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** EnderChestBlockEntity's opener-counter anonymous class uses the same R196 chestclosed event. */
@Mixin(targets = "net.minecraft.world.level.block.entity.EnderChestBlockEntity$1")
public abstract class R196EnderChestCloseSoundMixin {
	@ModifyArg(method = "onClose", at = @At(value = "INVOKE", target =
			"Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"), index = 4)
	private SoundEvent mite$r196EnderChestCloseSound(SoundEvent original) {
		return MiteSounds.RANDOM_CHEST_CLOSED;
	}
}
