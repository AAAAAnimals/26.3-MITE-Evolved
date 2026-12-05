package com.mite.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.stream.Stream;

/**
 * S1-066 主线01：地下世界群系源（canonical {@code acq.underworld} / {@code BiomeGenUnderworld}）。
 * WorldProviderUnderworld.b 的 acy(acq.underworld,1.0F,0.0F)：独立地下世界身份，不借用下界荒地。
 */
public final class MiteUnderworldBiomeSource extends BiomeSource {
	public static final ResourceKey<Biome> UNDERWORLD = ResourceKey.create(Registries.BIOME,
			Identifier.fromNamespaceAndPath("mite", "underworld"));
	public static final MapCodec<MiteUnderworldBiomeSource> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
			Codec.LONG.fieldOf("seed").forGetter(s -> s.seed),
			RegistryOps.retrieveGetter(Registries.BIOME))
			.apply(inst, MiteUnderworldBiomeSource::new));

	private final long seed;
	private final Holder<Biome> underworld;

	public MiteUnderworldBiomeSource(long seed, HolderGetter<Biome> getter) {
		this.seed = seed;
		this.underworld = getter.getOrThrow(UNDERWORLD);
	}

	public long seed() {
		return this.seed;
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec() {
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes() {
		return Stream.of(this.underworld);
	}

	@Override
	public BiomeResolver createResolver(Climate.Sampler sampler) {
		return (quartX, quartY, quartZ) -> this.underworld;
	}
}
