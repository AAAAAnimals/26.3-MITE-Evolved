package com.mite.mixin;

import java.util.function.Function;
import net.minecraft.references.BlockItemId;
import net.minecraft.references.BlockItemIds;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 aqz:60/of:991-1018 cushions damage without returning the landing velocity. */
@Mixin(Blocks.class)
public abstract class R196BedLandingMixin {
	@Inject(method = "register(Lnet/minecraft/references/BlockItemId;Ljava/util/function/Function;Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)Lnet/minecraft/world/level/block/Block;",
			at = @At("HEAD"))
	private static void mite$r196BedLanding(BlockItemId id, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties, CallbackInfoReturnable<Block> cir) {
		if (BlockItemIds.BED.asList().contains(id)) {
			properties.bounceRestitution(0.0F);
		}
	}
}
