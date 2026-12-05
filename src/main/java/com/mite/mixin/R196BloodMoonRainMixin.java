package com.mite.mixin;

import com.mite.content.MiteMoon;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * R196 血月 24 小时内的「全生物群系降雨」（{@code abw.isInRain:5314} / {@code F:...} / {@code isSkyOvercast:...}）。
 *
 * <pre>
 * isInRain(x,y,z):  isPrecipitating(true) &amp;&amp; (biome.G != 0 || isBloodMoon24HourPeriod()) &amp;&amp; !biome.isFreezing() ...
 * F(x,y,z):         isPrecipitating(true) &amp;&amp; (biome.G != 0 || isBloodMoon24HourPeriod()) ...
 * isSkyOvercast:    isPrecipitating(true) &amp;&amp; (biome.hasRainfall() || isBloodMoon24HourPeriod())
 * </pre>
 *
 * <p>即血月当天**沙漠等无降水生物群系也下雨**（冻结生物群系仍为雪）。端口落在
 * {@code Level.precipitationAt(BlockPos)}（现代降水判定的唯一汇合点）。
 *
 * <p><b>登记（近似）</b>：R196 {@code isPrecipitating(true)} 以现代 {@code isRaining()} 等效；
 * {@code biome.isFreezing()} 以现代 {@code getPrecipitationAt == SNOW} 等效。
 */
@Mixin(Level.class)
public abstract class R196BloodMoonRainMixin {
	@ModifyReturnValue(method = "precipitationAt", at = @At("RETURN"))
	private Biome.Precipitation mite$bloodMoonRain(Biome.Precipitation original, BlockPos pos) {
		if (original != Biome.Precipitation.NONE) {
			return original;
		}

		Level self = (Level) (Object) this;

		if (!self.dimension().equals(Level.OVERWORLD) || !self.isRaining()
				|| !MiteMoon.isBloodMoon(self.getOverworldClockTime())) {
			return original;
		}

		if (!self.canSeeSky(pos)
				|| self.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos).getY() > pos.getY()) {
			return original;
		}

		Biome biome = self.getBiome(pos).value();

		if (biome.getPrecipitationAt(pos, self.getSeaLevel()) == Biome.Precipitation.SNOW) {
			return original; // 冻结生物群系仍为雪
		}

		return Biome.Precipitation.RAIN;
	}
}
