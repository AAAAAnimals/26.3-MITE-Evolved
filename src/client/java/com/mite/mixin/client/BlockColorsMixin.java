package com.mite.mixin.client;

import java.util.List;

import com.mite.client.MiteGrassTintSource;

import net.minecraft.client.color.block.BlockColors;
import net.minecraft.world.level.block.Blocks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 用 {@link MiteGrassTintSource}（canonical {@code aon.c} 践踏褐化）替换原版草方块着色源。
 *
 * <p>现代无 Fabric 颜色注册 API，故在 {@code BlockColors.createDefault():24} 注册草方块后，
 * 于 RETURN 覆盖同一方块的颜色源；未践踏时行为与原版 {@code BlockTintSources.grassBlock()} 等价。
 */
@Mixin(BlockColors.class)
public class BlockColorsMixin {
	@Inject(method = "createDefault", at = @At("RETURN"))
	private static void mite$trampledGrassTint(CallbackInfoReturnable<BlockColors> cir) {
		cir.getReturnValue().register(List.of(new MiteGrassTintSource()), Blocks.GRASS_BLOCK);
	}
}
