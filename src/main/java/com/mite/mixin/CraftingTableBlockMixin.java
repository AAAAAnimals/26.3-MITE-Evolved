package com.mite.mixin;

import com.mite.content.MiteBlockSolidity;
import com.mite.content.MiteCraftingTier;
import com.mite.content.MiteToolTable;
import com.mite.content.MiteToolTablePayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MITE R122/R149：工作台上方有实体方块或液体时无法使用；打开工具台时记录并同步其硬度等级。
 *
 * <p>canonical {@code arv.onBlockActivated:82-92}：门条件 = {@code world.isAirOrPassableBlock(x, y+1, z, false)}
 * **且** {@code block_above == null || !block_above.hidesAdjacentSide(world, x, y+1, z, this, 1)}。
 * {@code abw.isAirOrPassableBlock:5537-5555} 逐分支：{@code y < 0 || y > 255 → true}（越界即可通行）；
 * {@code block_id == 0（空气）→ true}；否则 {@code include_liquid=false && isLiquid() → false}，
 * 其余 {@code !isSolid(...)}。**旧实现漏掉「空气 ⇒ 通行」分支**：{@code MiteBlockSolidity.isSolid} 建模的是
 * canonical {@code aqz.isSolid}（从不接收空气），空气不在其非实心表里 ⇒ {@code isSolid(AIR)=true} ⇒
 * 自由摆放的工作台恒 FAIL、GUI 永不打开（#4/#17 同批，FIX-169）。
 *
 * <p>arv:84-87 的两层门均由 MiteR196PlantSupport 提供；保留已有工具台等级接线。
 */
@Mixin(CraftingTableBlock.class)
public class CraftingTableBlockMixin {
	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void mite$blockedAbove(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		if (!mite$isAirOrPassableAbove(level, pos)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}

	/** axk:12-15: the 3x3 screen names the actual tool material, not container.crafting. */
	@Inject(method = "getMenuProvider", at = @At("RETURN"), cancellable = true, require = 1)
	private void mite$toolTableTitle(BlockState state, Level level, BlockPos pos,
			CallbackInfoReturnable<net.minecraft.world.MenuProvider> cir) {
		cir.setReturnValue(new net.minecraft.world.SimpleMenuProvider(
				(id, inventory, player) -> new net.minecraft.world.inventory.CraftingMenu(id, inventory,
						net.minecraft.world.inventory.ContainerLevelAccess.create(level, pos)),
				state.getBlock().getName()));
	}

	/** canonical {@code abw.isAirOrPassableBlock(x, y+1, z, false)}（{@code abw:5537-5555}）。 */
	private static boolean mite$isAirOrPassableAbove(Level level, BlockPos pos) {
		int aboveY = pos.getY() + 1;

		if (aboveY < 0 || aboveY > 255) {
			return true;   // canonical: y < 0 || y > 255 -> true
		}

		return com.mite.content.MiteR196PlantSupport.allowsWorkbenchBelow(level.getBlockState(pos.above()));
	}

	@Inject(method = "useWithoutItem", at = @At("TAIL"))
	private void mite$markToolTable(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		if (level.isClientSide()) {
			return;
		}

		int tier = MiteToolTable.tierOf(state.getBlock());

		if (tier >= 0 && player instanceof ServerPlayer serverPlayer
				&& serverPlayer.containerMenu instanceof MiteCraftingTier menu) {
			menu.mite$setToolTableTier(tier);
			ServerPlayNetworking.send(serverPlayer, new MiteToolTablePayload(serverPlayer.containerMenu.containerId, tier));
		}
	}
}
