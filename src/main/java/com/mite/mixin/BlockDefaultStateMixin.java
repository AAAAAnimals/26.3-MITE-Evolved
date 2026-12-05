package com.mite.mixin;

import com.mite.content.MiteCropState;
import com.mite.content.MiteLeafDecay;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * MITE 作物状态属性 {@code mite_dead}/{@code mite_blighted} 由 {@link CropBlockMixin} 在
 * {@code createBlockStateDefinition} 末尾追加；{@link net.minecraft.world.level.block.state.properties.BooleanProperty}
 * 的候选值顺序是 {@code [true,false]}，新属性的状态默认值因此是 {@code true} —— 结果是**任何新放置的作物**
 * 一出生就 {@code mite_dead=true}/{@code mite_blighted=true}，永不生长（实测 {@code setblock wheat[age=0]}
 * 同 tick 即匹配 {@code wheat[mite_blighted=true]}）。
 *
 * <p>这里在方块注册默认状态时把这两个属性强制置 false，恢复“新作物是活的”这一基本语义。
 */
@Mixin(Block.class)
public class BlockDefaultStateMixin {
	@ModifyVariable(method = "registerDefaultState", at = @At("HEAD"), argsOnly = true)
	private BlockState mite$clearCropDefaultFlags(BlockState state) {
		if (state.hasProperty(MiteCropState.DEAD)) {
			state = state.setValue(MiteCropState.DEAD, false);
		}
		if (state.hasProperty(MiteCropState.BLIGHTED)) {
			state = state.setValue(MiteCropState.BLIGHTED, false);
		}
		// BooleanProperty starts with true; R196 leaf metadata bit 8 starts clear.
		if (state.hasProperty(MiteLeafDecay.CHECK)) {
			state = state.setValue(MiteLeafDecay.CHECK, false);
		}
		return state;
	}
}
