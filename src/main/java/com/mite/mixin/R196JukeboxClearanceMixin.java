package com.mite.mixin;

import com.mite.content.MiteBlockSolidity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 yr:31-54 / aow:15-28: manual record interaction requires clearance above.
 * The modern insertion/ejection bodies remain in charge after this gate.
 * Availability tickets, broken block entities and noncanonical records remain partial.
 */
@Mixin(JukeboxBlock.class)
public class R196JukeboxClearanceMixin {
	private static boolean mite$isCanonicalRecord(ItemStack stack) {
		if (stack.isEmpty()) return false;
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (id == null) return false;
		return switch (id.toString()) {
			case "minecraft:music_disc_13", "minecraft:music_disc_cat", "minecraft:music_disc_blocks",
					"minecraft:music_disc_chirp", "minecraft:music_disc_far", "minecraft:music_disc_mall",
					"minecraft:music_disc_mellohi", "minecraft:music_disc_stal", "minecraft:music_disc_strad",
					"minecraft:music_disc_ward", "minecraft:music_disc_11", "minecraft:music_disc_wait",
					"mite:record_underworld", "mite:record_descent", "mite:record_wanderer", "mite:record_legends" -> true;
			default -> false;
		};
	}

	private static boolean mite$hasRecordClearance(Level level, BlockPos pos) {
		BlockPos above = pos.above();
		// abw:5537-5555 uses the original 0..255 boundary, before querying availability.
		if (above.getY() < 0 || above.getY() > 255) return true;
		ChunkSource source = level.getChunkSource();
		int chunkX = above.getX() >> 4;
		int chunkZ = above.getZ() >> 4;
		// jr:26-27 requires a loaded server chunk. bdb:16-17/45-47 supplies client air.
		if (!source.hasChunk(chunkX, chunkZ)) return level.isClientSide();
		LevelChunk chunk = source.getChunkNow(chunkX, chunkZ);
		if (chunk == null) return level.isClientSide();
		BlockState state = chunk.getBlockState(above);
		if (state.isAir()) return true;
		if (BuiltInRegistries.BLOCK.getResourceKey(state.getBlock()).isEmpty()) return false;
		// aqz.isLiquid is the block material: contained water does not make a rail liquid.
		if (state.getBlock() instanceof LiquidBlock) return false;
		return !MiteBlockSolidity.isSolid(state);
	}

	@Inject(method = "useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
			at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$recordInsertClearance(ItemStack itemStack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
		if (!state.is(Blocks.JUKEBOX) || state.getValue(JukeboxBlock.HAS_RECORD)) return;
		ItemStack toInsert = player.getItemInHand(hand);
		if (mite$isCanonicalRecord(toInsert) && toInsert.has(DataComponents.JUKEBOX_PLAYABLE)
				&& level.getBlockEntity(pos) instanceof JukeboxBlockEntity && !mite$hasRecordClearance(level, pos)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}

	@Inject(method = "useWithoutItem(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
			at = @At("HEAD"), cancellable = true, require = 1)
	private void mite$recordEjectClearance(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
		if (state.is(Blocks.JUKEBOX) && state.getValue(JukeboxBlock.HAS_RECORD)
				&& level.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox
				&& mite$isCanonicalRecord(jukebox.getTheItem()) && !mite$hasRecordClearance(level, pos)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
