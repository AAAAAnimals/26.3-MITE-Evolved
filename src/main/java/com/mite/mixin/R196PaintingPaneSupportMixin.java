package com.mite.mixin;

import java.util.function.Predicate;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Keep the host support-box scan; append only the ordinary-pane veto for paintings. */
@Mixin(HangingEntity.class)
public abstract class R196PaintingPaneSupportMixin {
	@ModifyArg(method = "survives()Z", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/blockscan/BlockMatcher;filterState(Ljava/util/function/Predicate;)Lnet/minecraft/world/level/blockscan/BlockMatcher;"),
			index = 0, require = 1, allow = 1)
	private Predicate<BlockState> mite$r196PanePaintingSupport(Predicate<BlockState> original) {
		HangingEntity self = (HangingEntity) (Object) this;
		if (self instanceof Painting && self.getDirection().getAxis().isHorizontal()) {
			return original.and(state -> !state.is(Blocks.GLASS_PANE));
		}
		return original;
	}
}
