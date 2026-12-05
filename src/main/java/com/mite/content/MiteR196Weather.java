package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * R196 降水/阴天/受潮谓词：{@code abw.isPrecipitating(boolean):6523-6525}、
 * {@code abw.isSkyOvercast(int,int):5334-5341}、{@code abw.F:5317-5332}（列级精确降水）、
 * {@code acq.hasRainfall():107-109}、{@code acq.c():169-171} 与 {@code acq.canSpawnLightningBolt:173-175}、
 * 以及 {@code nn.G:1364-1366}「受潮」判定（{@code ae} 在水中 + 两处 {@code abw.F} 采样）。
 *
 * <p>分界说明（避免与 {@link MiteAiWorld#isInRain} 混淆）：canonical 有**两个**不同谓词 ——
 * {@code abw.isInRain:5308-5315} 用「{@code acq.G != 0} 且非 {@code isFreezing()}」，
 * 供 {@code og:598 !isInRain()} 的日光点燃分支；
 * {@code abw.F:5317-5332} 用「{@code !acq.c()} 且 {@code acq.canSpawnLightningBolt(血月)}」，
 * 供 {@code nn.G()} 的受潮计数。两者在雪原/无降雨生物群系上结果不同，故分开实现。
 *
 * <p>列几何（{@code adr.d:1313-1315} 见天、{@code adr.d:1592} 降水高度）沿用
 * {@link MiteAiWorld#canSeeSky} 与 {@link MiteAiWorld#precipitationHeight} 的既有注册方块口径；
 * 宿主光照引擎的存储等价是另一项依赖（本类不触碰）。
 */
public final class MiteR196Weather {
	/** {@code acq.m():117-119} 置 {@code T=false}：Hell(8)、Sky(9)、DesertHills(17)、DesertRiver(23)、Underworld(26)。 */
	private static final java.util.Set<Integer> NO_RAINFALL = java.util.Set.of(8, 9, 17, 23, 26);

	/** {@code acq.b():130-133} 置 {@code S=true}：Taiga(5)、FrozenOcean(10)、FrozenRiver(11)、IcePlains(12)、IceMountains(13)、TaigaHills(19)。 */
	private static final java.util.Set<Integer> SNOWY = java.util.Set.of(5, 10, 11, 12, 13, 19);

	private MiteR196Weather() {
	}

	/** {@code abw.isPrecipitating(true):6523-6525} = {@code i(1.0F) > 0.2}。 */
	public static boolean isPrecipitating(Level level) {
		return level.getRainLevel(1.0F) > 0.2F;
	}

	/** {@code acq.hasRainfall():107-109} = {@code T && G > 0.0F}；未登记道（NaN 哨兵）一律 false。 */
	public static boolean hasRainfall(Level level, int x, int z) {
		int id = MiteAgricultureClimate.biomeId(level, new BlockPos(x, 0, z));
		if (NO_RAINFALL.contains(id)) return false;
		MiteBiomeCatalog.Entry biome = MiteBiomeCatalog.find(id);
		return biome != null && biome.rainfall > 0.0F;
	}

	/** {@code acq.c():169-171} 与 {@code acq.canSpawnLightningBolt():173-175} = {@code !S && (T || 血月)}。 */
	public static boolean canSpawnLightningBolt(Level level, int x, int z) {
		int id = MiteAgricultureClimate.biomeId(level, new BlockPos(x, 0, z));
		if (SNOWY.contains(id)) return false;
		return hasRainfall(level, x, z) || MiteMoon.isBloodMoon(level.getOverworldClockTime(), false);
	}

	/** {@code abw.isSkyOvercast(int,int):5334-5341} = 降水强度 &gt; 0.2 且（{@code hasRainfall()} 或血月）。 */
	public static boolean isSkyOvercast(Level level, int x, int z) {
		if (!isPrecipitating(level)) return false;
		return hasRainfall(level, x, z) || MiteMoon.isBloodMoon(level.getOverworldClockTime(), false);
	}

	/** {@code abw.F:5317-5332}：列级精确降水（见天 + 降水高度 &lt;= y + 可雷击生物群系）。 */
	public static boolean precipitatesAt(Level level, int x, int y, int z) {
		if (!isPrecipitating(level)) return false;
		if (!MiteAiWorld.canSeeSky(level, new BlockPos(x, y, z))) return false;
		if (MiteAiWorld.precipitationHeight(level, x, z) > y) return false;
		return canSpawnLightningBolt(level, x, z);
	}

	/**
	 * {@code abw.isInRain(int,int,int):5308-5315}：{@code isPrecipitating(true)} 且
	 * （{@code biome.G != 0.0F} 或血月24h 期）且 {@code !biome.isFreezing()} 且见天且降水高度 &lt;= y。
	 *
	 * <p>与 {@link #precipitatesAt}（canonical {@code abw.F:5317-5332}）的分界：F 用
	 * {@code !acq.c() && acq.canSpawnLightningBolt(血月)}，本方法用 {@code G != 0 && !isFreezing()}；
	 * canonical 本身就是两套谓词（{@code og:598} 用 isInRain、{@code nn.G:1364-1366} 用 F），
	 * 在雪原/无降雨生物群系上结果不同，不可合并。
	 *
	 * <p>消费方：{@code ub.java:542-545}（EntityVillager 的 {@code a(int,int,int)} 雨天覆写）。
	 */
	public static boolean isInRain(Level level, int x, int y, int z) {
		if (!isPrecipitating(level)) {
			return false;
		}
		int id = MiteAgricultureClimate.biomeId(level, new BlockPos(x, 0, z));
		// acq.isFreezing():247-249 = F <= 0.15F，与 acq.b():130-133 置 S=true 的六族是同一集合。
		if (SNOWY.contains(id)) {
			return false;
		}
		// acq.G 是 raw rainfall（不带 hasRainfall 的 T 门）；未登记道（NaN 哨兵）按 0 处理。
		MiteBiomeCatalog.Entry biome = MiteBiomeCatalog.find(id);
		boolean rainfall = !NO_RAINFALL.contains(id) && biome != null && biome.rainfall > 0.0F;
		if (!rainfall && !MiteMoon.isBloodMoon(level.getOverworldClockTime(), false)) {
			return false;
		}
		if (!MiteAiWorld.canSeeSky(level, new BlockPos(x, y, z))) {
			return false;
		}
		return MiteAiWorld.precipitationHeight(level, x, z) <= y;
	}

	/**
	 * {@code nn.G:1364-1366}：{@code ae}（材质水）或脚部与 {@code 脚 + P} 两处 {@code abw.F} 命中。
	 *
	 * <p>{@code ae} 是**方块材质**判水（{@code abw:2938-2941}：方块材质 == {@code akc.h}），
	 * 不是宿主的流体态 {@code isInWater()}（后者把 waterlogged 方块内的实体也算成「在水中」）⇒
	 * 改走 {@link MiteWetTicks#isInWaterMaterial}（{@code MiteFluidQuery.scanWater}，
	 * 与 {@code nn:1386-1407 I()} 同形盒）。
	 */
	public static boolean isWet(LivingEntity entity) {
		if (MiteWetTicks.isInWaterMaterial(entity)) return true;
		Level level = entity.level();
		int x = Mth.floor(entity.getX());
		int z = Mth.floor(entity.getZ());
		if (precipitatesAt(level, x, Mth.floor(entity.getY()), z)) return true;
		return precipitatesAt(level, x, Mth.floor(entity.getY() + entity.getBbHeight()), z);
	}
}
