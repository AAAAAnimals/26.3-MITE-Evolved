package com.mite.mixin;

import com.mite.content.MiteContentRemoval;
import com.mojang.datafixers.util.Pair;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;

import java.util.function.Consumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 主世界生物群系源是硬编码的 {@link OverworldBiomeBuilder}。删除群系后，它仍会引用已删群系，
 * 导致区块生成崩。这里给它产出的 biome 列表包一层过滤器，**丢弃已删群系**。
 */
@Mixin(OverworldBiomeBuilder.class)
public class OverworldBiomeBuilderMixin {
	@ModifyVariable(method = "addBiomes", at = @At("HEAD"), argsOnly = true)
	private Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mite$filterRemovedBiomes(
			Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> original
	) {
		return pair -> {
			ResourceKey<Biome> key = pair.getSecond();

			if (key != null && MiteContentRemoval.REMOVED_BIOMES.contains(key.identifier().toString())) {
				return;
			}

			original.accept(pair);
		};
	}
}
