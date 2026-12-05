package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mite.content.W01OreState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** apr:12-18,107-109. BlockBehaviour initializes effectiveDrops before Block builds states. */
@Mixin(Block.class)
public class W01OrePlacedMixin {
	@WrapOperation(method = "<init>", at = @At(value = "INVOKE", target =
			"Lnet/minecraft/world/level/block/Block;createBlockStateDefinition(Lnet/minecraft/world/level/block/state/StateDefinition$Builder;)V"))
	private void mite$ordinaryOreProperty(Block block, StateDefinition.Builder<Block, BlockState> builder,
			Operation<Void> original) {
		original.call(block, builder);
		block.getLootTable().ifPresent(key -> {
			Identifier id = key.identifier();
			if (id.getPath().startsWith("blocks/") && W01OreState.isAprOre(
					Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath().substring(7)))) {
				builder.add(W01OreState.PLACED);
			}
		});
	}

	@ModifyVariable(method = "registerDefaultState", at = @At("HEAD"), argsOnly = true)
	private BlockState mite$naturalOreDefault(BlockState state) {
		return state.hasProperty(W01OreState.PLACED) ? state.setValue(W01OreState.PLACED, false) : state;
	}

	@ModifyReturnValue(method = "getStateForPlacement", at = @At("RETURN"))
	private BlockState mite$placedOre(BlockState state, BlockPlaceContext context) {
		return state != null && state.hasProperty(W01OreState.PLACED)
				? state.setValue(W01OreState.PLACED, true) : state;
	}
}
