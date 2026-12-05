package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code BlockFlowerPotMulti.java:26-47}：**盆里已有花**时手持另一朵花右击 ⇒ 先掉出旧花、播
 * {@code "random.pop"}（音量 0.1、音高 {@code ((r1-r2)*0.7+1.0)*2.0}），再写入新花；创造模式不扣物品。
 *
 * <p>现代 {@code FlowerPotBlock.useItemOn}（{@code FlowerPotBlock.java:47-73}）在
 * {@code !this.isEmpty()} 时直接 {@code CONSUME} ⇒ 不换花、不掉旧花。
 */
@Mixin(FlowerPotBlock.class)
public class FlowerPotBlockMixin {
	@Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void mite$r196SwapFlower(ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hit,
			CallbackInfoReturnable<InteractionResult> cir) {
		Block oldPlant = ((FlowerPotBlock) (Object) this).getPotted();
		Block newPot = stack.getItem() instanceof BlockItem item ? mite$potFor(item.getBlock()) : null;
		// aoj:47-48/69-76, BlockFlowerPotMulti:28-29/50-56: false before any effect.
		if (newPot == null || ((FlowerPotBlock) newPot).getPotted() == oldPlant) {
			cir.setReturnValue(InteractionResult.PASS);
			return;
		}
		if (!level.isClientSide()) {
			if (oldPlant != Blocks.AIR) {
				Block.popResource(level, pos, new ItemStack(oldPlant));
				RandomSource random = level.getRandom();
				float pitch = ((random.nextFloat() - random.nextFloat()) * 0.7F + 1.0F) * 2.0F;
				level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.1F, pitch);
			}
			level.setBlock(pos, newPot.defaultBlockState(), 2);
			if (!player.getAbilities().instabuild) {
				stack.shrink(1);
			}
		}
		cir.setReturnValue(InteractionResult.SUCCESS);
	}

	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void mite$r196NoEmptyHandRemoval(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		cir.setReturnValue(InteractionResult.PASS); // aoj:46-48 / BlockFlowerPotMulti:27-29
	}

	private static Block mite$potFor(Block plant) {
		for (var entry : com.mite.content.MiteBlocks.FLOWERS.entrySet()) {
			if (entry.getValue() == plant) return com.mite.content.MiteBlocks.POTTED.get(entry.getKey());
		}
		if (plant == com.mite.content.MiteBlocks.WITHERWOOD) {
			return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
					net.minecraft.resources.Identifier.fromNamespaceAndPath("mite", "potted_witherwood"));
		}
		if (plant == Blocks.OAK_SAPLING) return Blocks.POTTED_OAK_SAPLING;
		if (plant == Blocks.SPRUCE_SAPLING) return Blocks.POTTED_SPRUCE_SAPLING;
		if (plant == Blocks.BIRCH_SAPLING) return Blocks.POTTED_BIRCH_SAPLING;
		if (plant == Blocks.JUNGLE_SAPLING) return Blocks.POTTED_JUNGLE_SAPLING;
		if (plant == Blocks.RED_MUSHROOM) return Blocks.POTTED_RED_MUSHROOM;
		if (plant == Blocks.BROWN_MUSHROOM) return Blocks.POTTED_BROWN_MUSHROOM;
		if (plant == Blocks.CACTUS) return Blocks.POTTED_CACTUS;
		if (plant == Blocks.DEAD_BUSH) return Blocks.POTTED_DEAD_BUSH;
		if (plant == Blocks.FERN) return Blocks.POTTED_FERN;
		return null;
	}
}
