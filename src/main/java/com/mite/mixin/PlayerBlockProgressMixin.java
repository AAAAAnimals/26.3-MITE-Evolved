package com.mite.mixin;

import com.mite.content.MitePortableBlocks;
import com.mite.content.MiteStartingBlockHardness;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** uf.getDamageVsBlock：替换现代/30或/100进度，不改写原浮点除法顺序。 */
@Mixin(BlockBehaviour.class)
public class PlayerBlockProgressMixin {
	@Inject(method = "getDestroyProgress", at = @At("HEAD"), cancellable = true)
	private void mite$progress(BlockState state, Player player, BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
		float hardness = state.getDestroySpeed(level, pos);

		if (hardness == 0.0F || hardness < 0.0F) {
			cir.setReturnValue(MiteStartingBlockHardness.damage(hardness, 0.0F));
			return;
		}

		// uf:872-874：便携方块起手强度 = min_str = 4×硬度（绕过工具门，工具层由 MitePortableBlocks 注入）；
		// 其后现代效果/水中/离地（Player.getDestroySpeed）与末尾能量/HARVESTING（PlayerToolSpeedMixin）照常施加，
		// 末尾按 uf:928 Math.max(str, min) 保证不低于 4×硬度。
		Float portableBase = MitePortableBlocks.portableBase(level, player, pos, state, hardness);
		float strength;

		if (portableBase != null) {
			MitePortableBlocks.beginPortable(portableBase.floatValue());

			try {
				strength = player.getDestroySpeed(state);
			} finally {
				MitePortableBlocks.endPortable();
			}

			strength = Math.max(strength, portableBase.floatValue());
		} else {
			strength = player.getDestroySpeed(state);
		}

		cir.setReturnValue(MiteStartingBlockHardness.damage(hardness, strength));
	}
}
