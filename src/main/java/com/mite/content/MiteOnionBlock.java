package com.mite.content;

import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** BlockOnion: anr subtype 5, with the R196 onion growth-stage carrier. */
public final class MiteOnionBlock extends CropBlock {
	public MiteOnionBlock(BlockBehaviour.Properties properties) { super(properties); }
	@Override public int getMaxAge() { return 7; }
	@Override protected net.minecraft.world.level.ItemLike getBaseSeedId() { return MiteFoods.ONION_ITEM; }
}
