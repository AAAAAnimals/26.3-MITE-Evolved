package com.mite.content;

import java.util.Comparator;
import java.util.stream.StreamSupport;

import net.fabricmc.fabric.impl.registry.sync.RemovableIdMapper;
import net.minecraft.core.IdMapper;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps the wire state IDs aligned with Fabric's remote block-registry remap. */
public final class MiteBlockStateIds {
	private MiteBlockStateIds() {
	}

	public static void rebuildAfterPruning() {
		Registry<Block> blocks = BuiltInRegistries.BLOCK;
		IdMapper<BlockState> states = Block.BLOCK_STATE_REGISTRY;
		// Fabric API's StateIdTracker uses this same clear operation when applying
		// the remote registry map. Keep the mapper object: codecs may retain it.
		rebuild(blocks, blocks::getId, block -> block.getStateDefinition().getPossibleStates(),
				((RemovableIdMapper<?>) states)::fabric_clear, states::add);
	}

	static <B, S> void rebuild(Iterable<B> blocks, java.util.function.ToIntFunction<B> rawId,
			java.util.function.Function<B, ? extends Iterable<S>> possibleStates, Runnable clear,
			java.util.function.Consumer<S> add) {
		clear.run();
		StreamSupport.stream(blocks.spliterator(), false)
				.sorted(Comparator.comparingInt(rawId))
				.forEachOrdered(block -> possibleStates.apply(block).forEach(add));
	}
}
