package com.mite.mixin;

import net.minecraft.world.level.block.DragonEggBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** aob -> akc.C defaults to mobility zero, so ast moves the egg instead of dropping it. */
@Mixin(DragonEggBlock.class)
public abstract class R196DragonEggMobilityMixin {
	@ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
	private static BlockBehaviour.Properties mite$pushEgg(BlockBehaviour.Properties properties) {
		return properties.pushReaction(PushReaction.PUSH_PULL);
	}
}
