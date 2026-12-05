package com.mite.mixin;

import com.mite.content.MiteCauldronInteraction;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * canonical {@code anj.onBlockActivated:74-166}（R196 炼药锅交互链，从 A 窗转来的归属项）。
 *
 * <p>注入点：{@code AbstractCauldronBlock.useItemOn(ItemStack,BlockState,Level,BlockPos,Player,InteractionHand,
 * BlockHitResult)}（{@code mc-26.3-src:52-63}；**全类族唯一声明** —— {@code LayeredCauldronBlock} 等均未覆写，
 * 故 HEAD 注入覆盖 {@code CAULDRON}/{@code WATER_CAULDRON}/{@code LAVA_CAULDRON}/{@code POWDER_SNOW_CAULDRON}，
 * 由 {@link MiteCauldronInteraction#volume} 把非 R196 锅（返回 {@code -1}）原样交回现代）。
 *
 * <p>R196 的决策是**最终**的（含「不交互」）：{@link MiteCauldronInteraction#interact} 返回 {@code null} 才不取消
 * ⇒ 否则 {@code cir.setReturnValue(result)}（{@code SUCCESS}/{@code PASS}），与 canonical
 * {@code return action_performed} 的 true/false 语义一致（false = 交回物品右击，现代 {@code PASS} 同义）。
 */
@Mixin(AbstractCauldronBlock.class)
public class R196CauldronInteractionMixin {
	/** anj.getMultipleBounds:42-48: flat 5/16 floor and four 1/8 walls. */
	@Inject(method = "getShape", at = @At("HEAD"), cancellable = true)
	private void mite$canonicalCauldronBounds(BlockState state, net.minecraft.world.level.BlockGetter level,
			BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context,
			CallbackInfoReturnable<net.minecraft.world.phys.shapes.VoxelShape> cir) {
		if (MiteCauldronInteraction.volume(state) < 0) return;
		cir.setReturnValue(net.minecraft.world.phys.shapes.Shapes.or(
				net.minecraft.world.level.block.Block.box(0, 0, 0, 16, 5, 16),
				net.minecraft.world.level.block.Block.box(0, 0, 0, 2, 16, 16),
				net.minecraft.world.level.block.Block.box(0, 0, 0, 16, 16, 2),
				net.minecraft.world.level.block.Block.box(14, 0, 0, 16, 16, 16),
				net.minecraft.world.level.block.Block.box(0, 0, 14, 16, 16, 16)));
	}

	@Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void mite$r196CauldronInteraction(ItemStack itemStack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
		InteractionResult result = MiteCauldronInteraction.interact(state, level, pos, player, hand, itemStack);

		if (result != null) {
			cir.setReturnValue(result);
		}
	}
}
