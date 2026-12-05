package com.mite.mixin;

import com.mite.content.MiteStemGrowth;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** aqq.dropBlockAsEntityItem:289-297: only live stage-zero stems return the planted seed. */
@Mixin(BlockBehaviour.class)
public class StemHarvestMixin {
	@Inject(method = "getDrops", at = @At("HEAD"), cancellable = true)
	private void mite$stemDrops(BlockState state, LootParams.Builder params, CallbackInfoReturnable<List<ItemStack>> cir) {
		if (!state.is(Blocks.PUMPKIN_STEM) && !state.is(Blocks.MELON_STEM)) return;
		if (params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof Player
				&& params.getOptionalParameter(LootContextParams.EXPLOSION_RADIUS) == null
				&& !state.getValue(MiteStemGrowth.DEAD) && state.getValue(StemBlock.AGE) == 0) {
			params.getLevel().getRandom().nextFloat();
			cir.setReturnValue(List.of(new ItemStack(state.is(Blocks.PUMPKIN_STEM) ? Items.PUMPKIN_SEEDS : Items.MELON_SEEDS)));
		} else cir.setReturnValue(List.of());
	}
}
