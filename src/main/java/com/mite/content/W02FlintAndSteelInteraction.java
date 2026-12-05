package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** R196 xw:21-98. One shared server action follows either successful interaction branch. */
public final class W02FlintAndSteelInteraction {
	private W02FlintAndSteelInteraction() { }

	/** xw:31-62: every entity consumes the interaction, even when it cannot be ignited. */
	public static InteractionResult interactEntity(Player player, Entity target, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || target.isRemoved()) {
			return InteractionResult.PASS;
		}
		ItemStack original = player.getItemInHand(hand);
		ItemStack before = original.copy();
		if (!player.level().isClientSide()) {
			boolean ignite = false;
			if (target instanceof Chicken) {
				ignite = true;
			} else if (target instanceof Sheep sheep) {
				ignite = !sheep.isSheared();
			} else if (target instanceof Wolf wolf) {
				if (wolf instanceof MiteHellhound) {
					wolf.setTarget(player);
				} else if (wolf instanceof MiteDireWolf) {
					ignite = wolf.isTame();
					wolf.setTarget(player);
				} else {
					ignite = true;
				}
			}
			if (ignite) {
				// EntityFireProtectionMixin supplies nn:618-627's +10 and abg reduction once.
				target.igniteForSeconds(6.0F);
			}
			igniteSoundAndDamage(player, hand, original, before);
		}
		return InteractionResult.SUCCESS;
	}

	/** xw:66-98: TNT is tested before the neighbour-air/edit checks. */
	public static InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		if (player == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.FAIL;
		ItemStack original = player.getItemInHand(context.getHand());
		ItemStack before = original.copy();
		BlockPos hit = context.getClickedPos();
		if (level.getBlockState(hit).is(Blocks.TNT)) {
			if (!level.isClientSide()) igniteTnt(level, hit, player);
		} else {
			BlockPos neighbour = hit.relative(context.getClickedFace());
			if (!level.isEmptyBlock(neighbour)) return InteractionResult.FAIL;
			// RaycastCollision:195 -> uf:1990 -> ye.z -> yc:959: Flint permits editing.
			// Do not substitute the host's CanPlaceOn adventure-tag test here.
			if (!level.isClientSide()) {
				level.setBlock(neighbour, W02SparkBlock.instance().defaultBlockState(), 3);
			}
		}
		if (!level.isClientSide()) igniteSoundAndDamage(player, context.getHand(), original, before);
		return InteractionResult.SUCCESS;
	}

	/** are:42-54: construct, spawn, fuse sound, then remove the block; no extra game-rule gate. */
	private static void igniteTnt(Level level, BlockPos pos, Player player) {
		PrimedTnt tnt = new PrimedTnt(level, pos.getX() + 0.5F, pos.getY() + 0.5F, pos.getZ() + 0.5F, player);
		level.addFreshEntity(tnt);
		// tc:8-9 gives N=0.98F/2; abw:1872 emits at legacy v-N.
		level.playSound(null, tnt.getX(), tnt.getY() - 0.98F / 2.0F, tnt.getZ(), SoundEvents.TNT_PRIMED,
				SoundSource.BLOCKS, 1.0F, 1.0F);
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
	}

	/** xw:21-27,93-94; abw:1865-1873 entity overload excludes no recipient. */
	private static void igniteSoundAndDamage(Player player, InteractionHand hand, ItemStack original, ItemStack before) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 1.0F,
				MiteR196ItemRandom.RANDOM.nextFloat() * 0.4F + 0.8F);
		player.getItemInHand(hand).hurtAndBreak(1, player, hand.asEquipmentSlot());
		ItemStack after = player.getItemInHand(hand);
		// uf:2555-2583 increments only when the held reference/value actually changed.
		// The sole suppression writer is armor's wh:185-188, consumed in that SAME
		// outer call by uf:2582; xw has no writer. Thus false is proven for this
		// Flint-only path, not a substitute for another item's suppression state.
		boolean suppressStatIncrement = false;
		if (!player.isCreative() && !suppressStatIncrement
				&& (after != original || !ItemStack.matches(before, after))) {
			player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(before.getItem()));
		}
	}
}
