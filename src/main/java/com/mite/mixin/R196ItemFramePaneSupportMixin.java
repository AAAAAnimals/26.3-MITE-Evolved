package com.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** oc.c(): ordinary panes have no flat solid face for a horizontal ordinary frame. */
@Mixin(ItemFrame.class)
public abstract class R196ItemFramePaneSupportMixin {
	@WrapOperation(method = "survives()Z", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/state/BlockState;isSolid()Z"),
			require = 1, allow = 1)
	private boolean mite$r196PaneFrameSupport(BlockState state, Operation<Boolean> original) {
		boolean solid = original.call(state);
		ItemFrame self = (ItemFrame) (Object) this;
		return solid && !(self.getType() == EntityTypes.ITEM_FRAME
				&& self.getDirection().getAxis().isHorizontal() && state.is(Blocks.GLASS_PANE));
	}
}
