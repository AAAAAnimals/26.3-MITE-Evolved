package com.mite.mixin;

import com.mite.content.MiteBlockSolidity;
import com.mite.content.MiteCurse;
import com.mite.player.MitePlayerData;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code ank.canOpenChest:266-273} 的**完整门**（O-184 `ank` 项；旧实现只做了其中一半）：
 * <pre>
 * ank:267  if (world.isAirOrPassableBlock(x, y+1, z, true) && !entity_living_base.hasCurse(Curse.cannot_open_chests, true)) {
 * ank:268-269    int[] coords = this.getUnifiedNeighborCoordinates(world, x, y, z);
 *                return coords == null || world.isAirOrPassableBlock(coords[0], coords[1]+1, coords[2], true);
 * ank:270-272  } else { return false; }
 * ank:283-284  开门失败 ⇒ world.playSoundAtBlock(x, y, z, "imported.random.chest_locked", 0.2F)
 * </pre>
 * 要点：① 上方门用 **{@code include_liquid = true}**（与工作台 `arv:84` 的 `false` 不同）；② **双箱**还要合并邻居上方
 * 同样可通行；③ 两条失败路径（`include_liquid` 门 or 诅咒）**都**播 `imported.random.chest_locked` 并阻止开箱。
 */
@Mixin(ChestBlock.class)
public class R196CannotOpenChestsMixin {
	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void mite$curseLockedChest(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
		if (!(player instanceof MitePlayerData data)) {
			return;
		}

		// ank:267：上方可通行（**include_liquid = true**）+ 无 `cannot_open_chests` 诅咒。
		boolean canOpen = MiteBlockSolidity.isAirOrPassableBlock(level, pos.above(), true)
				&& !data.mite$hasCurse(MiteCurse.CANNOT_OPEN_CHESTS, true);
		if (canOpen && state.getValue(ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
			// ank:268-269：双箱合并邻居的上方也必须可通行。
			BlockPos neighbour = pos.relative(ChestBlock.getConnectedDirection(state));
			canOpen = MiteBlockSolidity.isAirOrPassableBlock(level, neighbour.above(), true);
		}

		if (!canOpen) {
			// canonical ank:283-284 `world.playSoundAtBlock(x, y, z, "imported.random.chest_locked", 0.2F)`（服务端）。
			level.playSound(null, pos, com.mite.content.MiteSounds.RANDOM_CHEST_LOCKED,
					net.minecraft.sounds.SoundSource.BLOCKS, 0.2F, 1.0F);
			cir.setReturnValue(InteractionResult.SUCCESS);
		}
	}
}
