package com.mite.mixin;

import com.mite.content.MiteSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.ChestBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 ordinary and metal chests both close with the imported legacy random.chestclosed clip. */
@Mixin(ChestBlock.class)
public abstract class R196ChestCloseSoundMixin {
	@Inject(method = "getCloseChestSound", at = @At("HEAD"), cancellable = true)
	private void mite$r196CloseSound(CallbackInfoReturnable<SoundEvent> cir) {
		cir.setReturnValue(MiteSounds.RANDOM_CHEST_CLOSED);
	}
}
