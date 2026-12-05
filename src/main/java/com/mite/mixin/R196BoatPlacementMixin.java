package com.mite.mixin;

import com.mite.content.MiteBoatMotion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** R196 wm.onItemRightClick: 5-block selection, grid centre, snow adjustment, cardinal yaw, shrunken collision test. */
@Mixin(BoatItem.class)
public abstract class R196BoatPlacementMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mite$r196PlaceBoat(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if ((Object) this != Items.OAK_BOAT) return;
		cir.setReturnValue(InteractionResult.PASS);
		var from = player.getEyePosition();
		var view = player.getViewVector(1.0F);
		var hit = level.clip(new ClipContext(from, from.add(view.scale(5.0)), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
		if (hit.getType() != HitResult.Type.BLOCK) return;
		for (var entity : level.getEntities(player, player.getBoundingBox().expandTowards(view.scale(5.0)).inflate(1.0), EntitySelector.CAN_BE_PICKED)) {
			if (entity.getBoundingBox().inflate(entity.getPickRadius()).contains(from)) return;
		}
		BlockPos pos = hit.getBlockPos();
		if (level.getBlockState(pos).is(Blocks.SNOW)) pos = pos.below();
		var boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (boat == null) { cir.setReturnValue(InteractionResult.FAIL); return; }
		boat.setInitialPos(pos.getX() + 0.5F, pos.getY() + 1.0F, pos.getZ() + 0.5F);
		boat.setYRot(MiteBoatMotion.placementYaw(player.getYRot()));
		if (!level.noCollision(boat, boat.getBoundingBox().deflate(0.1))) { cir.setReturnValue(InteractionResult.FAIL); return; }
		if (!level.isClientSide()) {
			level.addFreshEntity(boat);
			player.getItemInHand(hand).consume(1, player);
		}
		cir.setReturnValue(InteractionResult.SUCCESS);
	}
}
