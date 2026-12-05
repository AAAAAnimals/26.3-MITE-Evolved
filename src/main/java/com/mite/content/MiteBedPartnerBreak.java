package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Scopes the shape update caused by removing one half of an R196 red bed. */
public record MiteBedPartnerBreak(ServerLevel level, BlockPos pos, BlockState state,
		Player player, boolean keep) {
	private static final ThreadLocal<MiteBedPartnerBreak> CURRENT = new ThreadLocal<>();

	public static BlockPos partnerPos(BlockPos pos, BlockState state) {
		return pos.relative(AbstractBedBlock.getConnectedDirection(state));
	}

	private static final Identifier RED_BED = Identifier.withDefaultNamespace("red_bed");

	public static boolean isRedBed(BlockState state) {
		return state.getBlock() instanceof BedBlock && RED_BED.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
	}

	public static boolean isPartner(BlockState state, BlockState partner) {
		return isRedBed(state) && partner.is(state.getBlock())
				&& state.getValue(AbstractBedBlock.PART) != partner.getValue(AbstractBedBlock.PART);
	}

	public static MiteBedPartnerBreak matching(LevelAccessor level, BlockPos pos, BlockState state) {
		MiteBedPartnerBreak scope = CURRENT.get();
		return scope != null && scope.level == level && scope.pos.equals(pos) && scope.state == state ? scope : null;
	}

	public boolean run(java.util.function.BooleanSupplier removal) {
		MiteBedPartnerBreak previous = CURRENT.get();
		CURRENT.set(this);
		try {
			return removal.getAsBoolean();
		} finally {
			if (previous == null) {
				CURRENT.remove();
			} else {
				CURRENT.set(previous);
			}
		}
	}
}
