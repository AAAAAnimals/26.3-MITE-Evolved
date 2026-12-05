package com.mite.content;

import net.minecraft.world.level.biome.Biome;

/** R196 acq.e(): high humidity is G > 0.85F, independent of precipitation enabled. */
public final class MiteAgricultureClimate {
	private MiteAgricultureClimate() {}
	public static boolean isHumid(Biome biome) {
		return biome.climateSettings.downfall() > 0.85F;
	}
	public static boolean hasRainfall(Biome biome) {
		return biome.hasPrecipitation() && biome.climateSettings.downfall() > 0.0F;
	}

	/**
	 * R196 {@code acq.F}（生群系温度）的**逐位置**取用：优先本列的 R196 群系 id
	 * （{@link MiteBiomeColumns} 256 列，同源世界生成）；缺失/未知时回退现代 {@code getBaseTemperature()}。
	 *
	 * <p>canonical 消费点（全部用 {@code acq.F} 而非现代群系温度）：作物/茎生长温度修正
	 * （{@code anr:33-40}、{@code BlockGrowingPlant:19-32}）、blight 温度修正
	 * （{@code anr.getBlightChanceModifierForBiome:134-146}）、农田干涸率（{@code aof.chanceOfDrying:34-42}）、
	 * 树苗群系门（{@code aqi.canGrowInBiome:138-147}）、甘蔗温度门（{@code aqe:27}）、
	 * 蓝莓丛（{@code BlockBush.getGrowthRate:166-172}）、骨粉草地花型（{@code BlockFlowerMulti:82-96}）。
	 */
	/** J2-09: acq.e():177-179 rainfall > 0.85F using the R196 biome id column (fallback: modern downfall). */
	public static boolean isHumid(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
		int id = biomeId(level, pos);
		return id >= 0 ? MiteBiomeCatalog.get(id).rainfall > 0.85F : isHumid(level.getBiome(pos).value());
	}

	/** J2-09: acq.hasRainfall() = T && rainfall > 0; T false only for Desert/Hell/Underworld/Sky/DesertHills/DesertRiver (acq.m()). */
	public static boolean hasRainfall(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
		return MiteR196Weather.hasRainfall(level, pos.getX(), pos.getZ());
	}

	public static float temperature(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
		int id = biomeId(level, pos);

		if (id >= 0) {
			return MiteBiomeCatalog.get(id).temperature;
		}

		return level.getBiome(pos).value().getBaseTemperature();
	}

	/**
	 * 该位置的 R196 群系 id（逐列 {@link MiteBiomeColumns}，同源世界生成）；无逐列数据时返回 {@code -1}。
	 * 供需要「R196 群系身份」（如 {@code acq.isJungleBiome/isSwampBiome}）而非仅温度的判定使用。
	 */
	public static int biomeId(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
		java.util.List<Integer> columns = ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) level.getChunkAt(pos))
				.getAttached(MiteBiomeColumns.TYPE);

		if (columns == null) {
			return -1;
		}

		int id = columns.get((pos.getX() & 15) + (pos.getZ() & 15) * 16);
		return MiteBiomeCatalog.find(id) != null ? id : -1;
	}
}
