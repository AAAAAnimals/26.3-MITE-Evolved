package com.mite.mixin;

import com.mite.content.MiteBlockCarryable;
import com.mite.content.MiteToolStats;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 yx extends the common xj tool wear path and adds right-click silk harvest. */
@Mixin(ShearsItem.class)
public abstract class R196ShearsRightClickMixin extends Item {
	protected R196ShearsRightClickMixin(Properties properties) {
		super(properties);
	}

	// ShearsItem overrides Item.mineBlock, bypassing ItemMineBlockDecayMixin.
	@Inject(method = "mineBlock", at = @At("HEAD"), cancellable = true)
	private void mite$r196ShearsMine(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner,
			CallbackInfoReturnable<Boolean> cir) {
		var tool = MiteToolStats.of(stack);
		if (tool != null && "shears".equals(tool.type())) {
			cir.setReturnValue(super.mineBlock(stack, level, state, pos, owner));
		}
	}

	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void mite$r196ShearsUse(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		Player player = context.getPlayer();
		if (player == null) return;
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		ItemStack stack = context.getItemInHand();
		// yx:74 canPlayerEditBlockHit
		if (!player.mayUseItemAt(pos, context.getClickedFace(), stack)) { cir.setReturnValue(InteractionResult.PASS); return; }
		BlockState state = level.getBlockState(pos);
		MiteToolStats.Tool tool = MiteToolStats.of(stack);
		// yx:76 canSilkHarvest (= canBeCarried, aqz:1628) && isEffectiveAgainstBlock
		if (tool == null || !MiteBlockCarryable.canBeCarried(state) || !MiteToolStats.isEffective(tool, state)) {
			cir.setReturnValue(InteractionResult.PASS); // yx:92/95 return false
			return;
		}
		if (level.isClientSide()) {
			cir.setReturnValue(InteractionResult.SUCCESS); // yx:78 swingArm
			return;
		}
		float hardness = state.getDestroySpeed(level, pos);
		// yx:85 info.dropBlockAsItself(true): drop block itself, then set air
		if (state.is(net.minecraft.world.level.block.Blocks.VINE) && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
			com.mite.content.MiteVineHarvest.spawnUnits(serverLevel, pos, state);
		} else {
			Block.popResource(level, pos, new ItemStack(state.getBlock()));
		}
		level.removeBlock(pos, false);
		// yx:86 "mob.sheep.shear" 1.0F,1.0F
		level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1.0F, 1.0F);
		// yx:87 tryDamageHeldItem(getToolDecayFromBreakingBlock) (xj:161-169)
		stack.hurtAndBreak(MiteToolStats.blockDecayAmount(tool, state, hardness), player, context.getHand().asEquipmentSlot());
		cir.setReturnValue(InteractionResult.SUCCESS);
	}
}
