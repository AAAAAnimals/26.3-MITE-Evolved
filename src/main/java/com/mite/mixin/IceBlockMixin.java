package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code aov.java:1-46}（{@code aoq} → {@code akc.w} 冰材质）的随机刻融化规则。
 *
 * <p>canonical {@code aov.updateTick:28-35}：
 * {@code if ((!world.isFreezing(x, z) || world.b(ach.b, x, y, z) > 11 - u[this.cF]) && arf.canMelt(world, x, y, z))}
 * ⇒ {@code melt}（{@code :23-25} 直接换成 {@code aqz.F} 水）。
 * 关键：**非冻结群系里亮度条件被短路** —— 只要该刻被随机选中且 {@code canMelt} 成立就融化；
 * 冻结群系才要求 {@code blockLight > 11 - 冰的光阻}（1.6.4 冰 {@code u[cF]} = 3 ⇒ 阈值 8）。
 *
 * <p>现代 {@code IceBlock.randomTick} 只有 {@code level.getBrightness(BLOCK,pos) > 11 - state.getLightBlock()}
 * 一支，没有群系短路，也没有 {@code canMelt} 的上方雪/冰族否决 ⇒ 本 mixin 整体替换该规则。
 * 掉落侧另见 {@code data/minecraft/loot_table/blocks/ice.json}（canonical {@code :43-45} 恒不掉落）。
 */
@Mixin(IceBlock.class)
public class IceBlockMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$r196IceMelt(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		BlockPos above = pos.above();
		BlockState aboveState = level.getBlockState(above);

		// arf.canMelt:71-74：上方为雪/冰族材质 ⇒ 不融（R196 材质只有 x=snow / y=crafted_snow / w=ice）。
		if (aboveState.is(Blocks.SNOW) || aboveState.is(Blocks.SNOW_BLOCK) || aboveState.is(Blocks.ICE)) {
			ci.cancel();
			return;
		}

		// acq.isFreezing:247-248 = biome.F <= 0.15F。
		boolean freezing = level.getBiome(pos).value().getBaseTemperature() <= 0.15F;
		// aov:30 `world.b(ach.b, x, y, z) > 11 - u[this.cF]`；1.6.4 冰 lightOpacity = 3 ⇒ 阈值 8。
		boolean lightAllows = level.getBrightness(LightLayer.BLOCK, pos) > 8;

		if (freezing && !lightAllows) {
			ci.cancel();
			return;
		}

		// aov.melt:23-25 → aqz.F（水）。
		level.setBlock(pos, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1), 3);
		ci.cancel();
	}
}
