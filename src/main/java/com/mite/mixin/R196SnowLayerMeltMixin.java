package com.mite.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * canonical R196 {@code arf.updateTick:82-92} 的**雪层融化**，替换现代 {@code SnowLayerBlock.randomTick} 的规则。
 *
 * <p><b>为何要替换</b>：26.3 自带规则（{@code SnowLayerBlock.java:99-105}）为
 * 「{@code level.getBrightness(LightLayer.BLOCK, pos) > 11} ⇒ {@code dropResources} + 移除整层」；
 * R196 是「{@code (!isFreezing(x,z) || blockLight(x,y+1,z) > 11) && arf.canMelt(...)} ⇒
 * metadata-1（**掉落为空**），metadata 0 才置空（{@code arf:76-80}）」—— 两套规则并存会**双重融化**且掉落/光位语义不同，
 * 故在此 HEAD 取消现代规则并逐条实施 R196。
 *
 * <p>条件三件，逐字对应：
 * <ul>
 *   <li>{@code !world.isFreezing(x,z)}：端口取 {@code level.getBiome(pos).getBaseTemperature() > 0.15F}
 *       （canonical {@code acq.isFreezing:247-248} = {@code this.F <= 0.15F}，含等号）；</li>
 *   <li>{@code world.b(ach.b, x, y+1, z) > 11}：**上方**那格的**方块光** > 11（{@code LightLayer.BLOCK}）；</li>
 *   <li>{@code arf.canMelt:71-74}：上方方块不是**雪/冰族材质**（{@code akc.x} snow / {@code akc.y} crafted_snow /
 *       {@code akc.w} ice；端口按方块集合映射，见实现）。</li>
 * </ul>
 *
 * <p>与 {@code MiteTimeForwardingRuntime} 的关系：端口的时间推进运行时会**再**调用一次
 * {@code state.randomTick(...)}（canonical {@code js.tickBlocksInFastForward}），故本 mixin 同时覆盖
 * 「现代随机刻」与「端口时间推进刻」两条路径（**结构性双刻为端口既有特性，登记**）。
 */
@Mixin(SnowLayerBlock.class)
public abstract class R196SnowLayerMeltMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void mite$r196SnowLayerMelt(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
			CallbackInfo ci) {
		ci.cancel();

		BlockPos above = pos.above();
		BlockState aboveState = level.getBlockState(above);

		// arf.canMelt:71-74：上方为**雪/冰族材质** ⇒ 不融。R196 材质 = `akc.x`(snow)/`akc.y`(crafted_snow)/`akc.w`(ice)
		// ⇒ 端口对应方块 = 雪层 / 雪方块 / 冰（R196 无 packed·frosted·blue ice，端口移除清单已删 ⇒ **不得引用**）。
		if (aboveState.is(Blocks.SNOW) || aboveState.is(Blocks.SNOW_BLOCK) || aboveState.is(Blocks.ICE)) {
			return;
		}

		boolean freezing = level.getBiome(pos).value().getBaseTemperature() <= 0.15F; // acq.isFreezing:247-248

		if (freezing && level.getBrightness(LightLayer.BLOCK, above) <= 11) {
			return; // 冻结群系且上方方块光 <= 11 ⇒ 不融
		}

		int layers = state.getValue(SnowLayerBlock.LAYERS);

		if (layers <= 1) {
			level.removeBlock(pos, false); // arf:79 `world.i(x,y,z)`（无掉落）
		} else {
			level.setBlock(pos, state.setValue(SnowLayerBlock.LAYERS, layers - 1), 3); // arf:79（flags 3）
		}
	}
}
