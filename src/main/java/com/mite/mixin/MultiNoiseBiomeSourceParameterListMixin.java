package com.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mite.content.MiteContentRemoval;
import com.mojang.datafixers.util.Pair;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 下界群系预设是**硬编码**在 {@code MultiNoiseBiomeSourceParameterList.Preset.NETHER}
 * （{@code MultiNoiseBiomeSourceParameterList.java:51-67}）里的 5 个群系：
 * nether_wastes / soul_sand_valley / crimson_forest / warped_forest / basalt_deltas。
 *
 * <p>主世界有 {@code OverworldBiomeBuilderMixin} 过滤已删群系，下界却没有对应入口；
 * 删除后的群系在下界参数表里仍是**未绑定的 Reference**，于是
 * {@code ChunkGenerator.validate → FeatureSorter.buildFeaturesPerStep → Holder.value()}
 * 抛 {@code Trying to access unbound value ... soul_sand_valley}，开世界时出现
 * “Failed to load level data or datapacks”失败屏。
 *
 * <p>修复：{@code parameters()} 是主世界/下界参数表对外唯一读取口
 * （{@code MultiNoiseBiomeSource.parameters()/collectPossibleBiomes()/getNoiseBiome} 都经它），
 * 这里在返回处丢弃引用已删群系的条目并缓存结果。过滤后下界只剩 {@code nether_wastes}，
 * 与 R196 单一地狱群系（1.6.4 {@code ChunkProviderHell}/{@code BiomeGenHell}）一致。
 */
@Mixin(MultiNoiseBiomeSourceParameterList.class)
public class MultiNoiseBiomeSourceParameterListMixin {
	@Unique
	private Climate.ParameterList<Holder<Biome>> mite$filteredParameters;

	@ModifyReturnValue(method = "parameters", at = @At("RETURN"))
	private Climate.ParameterList<Holder<Biome>> mite$filterRemovedBiomes(
			Climate.ParameterList<Holder<Biome>> original) {
		if (this.mite$filteredParameters != null) {
			return this.mite$filteredParameters;
		}

		List<Pair<Climate.ParameterPoint, Holder<Biome>>> values = original.values();
		List<Pair<Climate.ParameterPoint, Holder<Biome>>> kept = new ArrayList<>(values.size());

		for (Pair<Climate.ParameterPoint, Holder<Biome>> pair : values) {
			Holder<Biome> holder = pair.getSecond();

			if (holder != null
					&& holder.unwrapKey()
							.map(key -> MiteContentRemoval.REMOVED_BIOMES.contains(key.identifier().toString()))
							.orElse(false)) {
				continue;
			}

			kept.add(pair);
		}

		// 全部被删会引入空参数表导致取值 NPE；此时保留原表交由既有容错处理。
		this.mite$filteredParameters = (kept.isEmpty() || kept.size() == values.size())
				? original
				: new Climate.ParameterList<>(kept);
		return this.mite$filteredParameters;
	}
}
