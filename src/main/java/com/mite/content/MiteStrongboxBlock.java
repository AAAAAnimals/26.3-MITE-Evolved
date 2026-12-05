package com.mite.content;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** R196 BlockStrongbox: a metal chest container with a placing-player owner lock. */
public final class MiteStrongboxBlock extends ChestBlock {
	/** ank.a:204-239 owns this stream per block, rather than borrowing the world's stream. */
	final net.minecraft.util.RandomSource contentDropRandom = net.minecraft.util.RandomSource.create();
	public MiteStrongboxBlock(BlockBehaviour.Properties properties, Supplier<BlockEntityType<? extends ChestBlockEntity>> type) {
		super(type, SoundEvents.CHEST_OPEN, SoundEvents.CHEST_CLOSE, properties);
	}

	/** BlockStrongbox.getUnifiedNeighborCoordinates:28-29: never merge, including stale double states. */
	@Override public boolean chestCanConnectTo(BlockState state) {
		return false;
	}

	@Override public net.minecraft.world.level.block.DoubleBlockCombiner.NeighborCombineResult<? extends ChestBlockEntity> combine(
			BlockState state, Level level, BlockPos pos, boolean ignoreBeingBlocked) {
		return super.combine(state.setValue(TYPE, net.minecraft.world.level.block.state.properties.ChestType.SINGLE),
				level, pos, ignoreBeingBlocked);
	}

	@Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
		return super.getStateForPlacement(context).setValue(TYPE, net.minecraft.world.level.block.state.properties.ChestType.SINGLE);
	}

	@Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new MiteStrongboxBlockEntity(pos, state);
	}

	/** BlockStrongbox:14-20: record the placing player as owner. */
	@Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide() && placer instanceof Player player
				&& level.getBlockEntity(pos) instanceof MiteStrongboxBlockEntity box) {
			box.setOwner(player);
		}
	}

	/** BlockStrongbox:32-48: non-owner (non-creative) sees a locked chest instead of the menu. */
	@Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof MiteStrongboxBlockEntity box && !box.isOwner(player) && !player.isCreative()) {
			// canonical BlockStrongbox:38：`imported.random.chest_locked`（音量 0.2F、音高 1.0F；非主玩家/非创造）。
			if (!level.isClientSide() && box.getOpenNess(0.0F) == 0.0F) {
				level.playSound(null, pos, MiteSounds.RANDOM_CHEST_LOCKED, SoundSource.BLOCKS, 0.2F, 1.0F);
			}
			return InteractionResult.SUCCESS;
		}
		return super.useWithoutItem(state, level, pos, player, hit);
	}

	/** BlockStrongbox:85-87 applies to every own-block loot evaluation. Contents use a separate removal path. */
	@Override protected java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState state,
			net.minecraft.world.level.storage.loot.LootParams.Builder params) {
		var responsible = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY);
		var blockEntity = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
		if (!(responsible instanceof Player player) || player.isCreative()
				|| !(blockEntity instanceof MiteStrongboxBlockEntity box) || !box.isOwner(player)) {
			return java.util.List.of();
		}
		return super.getDrops(state, params);
	}

	/** BlockStrongbox:84-88 dropBlockAsEntityItem: only the owner gets the strongbox back. */
	@Override public void playerDestroy(net.minecraft.server.level.ServerLevel level, net.minecraft.server.level.ServerPlayer player,
			BlockPos pos, BlockState state, BlockEntity blockEntity, net.minecraft.world.item.ItemStack destroyedWith) {
		if (blockEntity instanceof MiteStrongboxBlockEntity box && !box.isOwner(player) && !player.isCreative()) {
			return;
		}
		super.playerDestroy(level, player, pos, state, blockEntity, destroyedWith);
	}
}
