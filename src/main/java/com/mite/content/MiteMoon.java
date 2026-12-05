package com.mite.content;

/**
 * MITE 月相系统。出处：反编译 {@code abw.java:2334-2374}。
 *
 * <ul>
 *   <li>血月：{@code (day+1) % 32 == 0} 且非蓝月</li>
 *   <li>蓝月：{@code (day+1) % 128 == 0}</li>
 *   <li>收获之月 / 幻月：分别由血月/蓝月时间 +8 天得到</li>
 * </ul>
 * 其中 {@code day = 世界时间 / 24000}。
 */
public final class MiteMoon {
	private static final long TICKS_PER_DAY = 24000L;
	private static final long HARVEST_OFFSET = 192000L; // 8 天

	private MiteMoon() {
	}

	private static long day(long worldTime) {
		return worldTime / TICKS_PER_DAY + 1L;
	}

	public static boolean isBlueMoon(long worldTime) {
		return day(worldTime) % 128L == 0L;
	}

	public static boolean isBloodMoon(long worldTime) {
		return day(worldTime) % 32L == 0L && !isBlueMoon(worldTime);
	}

	public static boolean isHarvestMoon(long worldTime) {
		return isBloodMoon(worldTime + HARVEST_OFFSET);
	}

	public static boolean isMoonDog(long worldTime) {
		return isBlueMoon(worldTime + HARVEST_OFFSET);
	}

	/**
	 * 原版月相 = canonical {@code aei.a(long):105-107}：{@code (int)(worldTime / 24000 + 1) % 8}。
	 * 0 = 满月、4 = 新月（{@code abw.w()} / {@code abw.isNewMoon():2312-2314}）。
	 */
	public static int phase(long worldTime) {
		return (int) (worldTime / TICKS_PER_DAY + 1L) % 8;
	}

	/** 原版满月相位（MITE {@code abw.w()==0}）。 */
	public static boolean isFullMoon(long worldTime) {
		return phase(worldTime) == 0;
	}

	/** 原版新月相位（MITE {@code abw.isNewMoon()} = {@code w()==4}，abw.java:2312-2314）。 */
	public static boolean isNewMoon(long worldTime) {
		return phase(worldTime) == 4;
	}

	/** R196 {@code abw.isDaytime(long):1676-1679}（{@code getAdjustedTimeOfDay > 5000 && < 19000}）。 */
	public static boolean isDaytime(long worldTime) {
		return !mite$isNight(worldTime);
	}

	/** R196 {@code abw.isBloodMoon(long, boolean):2334-2338}。 */
	public static boolean isBloodMoon(long worldTime, boolean exclusivelyAtNight) {
		if (exclusivelyAtNight && isDaytime(worldTime)) {
			return false;
		}

		return day(worldTime) % 32L == 0L && !isBlueMoon(worldTime, exclusivelyAtNight);
	}

	/** R196 {@code abw.isBlueMoon(long, boolean):2348-2350}。 */
	public static boolean isBlueMoon(long worldTime, boolean exclusivelyAtNight) {
		if (exclusivelyAtNight && isDaytime(worldTime)) {
			return false;
		}

		return day(worldTime) % 128L == 0L;
	}

	/** R196 {@code abw.isHarvestMoon(long, boolean):2360-2362}。 */
	public static boolean isHarvestMoon(long worldTime, boolean exclusivelyAtNight) {
		if (exclusivelyAtNight && isDaytime(worldTime)) {
			return false;
		}

		return isBloodMoon(worldTime + HARVEST_OFFSET, exclusivelyAtNight);
	}

	/** R196 {@code abw.isMoonDog(long, boolean):2368-2370}。 */
	public static boolean isMoonDog(long worldTime, boolean exclusivelyAtNight) {
		if (exclusivelyAtNight && isDaytime(worldTime)) {
			return false;
		}

		return isBlueMoon(worldTime + HARVEST_OFFSET, exclusivelyAtNight);
	}

	/** R196 {@code abw:6694} {@code is_blood_moon_day = isBloodMoon(t, false) && is_daytime}。 */
	public static boolean isBloodMoonDay(long worldTime) {
		return isBloodMoon(worldTime, false) && isDaytime(worldTime);
	}

	/** R196 {@code abw:6695} {@code is_blood_moon_night = isBloodMoon(t, false) && !is_daytime}。 */
	public static boolean isBloodMoonNight(long worldTime) {
		return isBloodMoon(worldTime, false) && !isDaytime(worldTime);
	}

	/** R196 {@code abw:6692} {@code is_harvest_moon_day}。 */
	public static boolean isHarvestMoonDay(long worldTime) {
		return isHarvestMoon(worldTime, false) && isDaytime(worldTime);
	}

	/** R196 {@code abw:6697} {@code is_blue_moon_day}。 */
	public static boolean isBlueMoonDay(long worldTime) {
		return isBlueMoon(worldTime, false) && isDaytime(worldTime);
	}

	/**
	 * R196 {@code abw.getMoonBrightness:2282-2296}：血月 0.6 / 收获之月 1.0 / 蓝月 1.1，
	 * 否则 {@code x() * 0.5 + 0.75}（{@code x()} = 月相亮度表 {@code aei.a}）。
	 */
	public static float moonBrightness(long worldTime, float phaseBrightness) {
		if (isBloodMoon(worldTime, false)) {
			return 0.6F;
		}

		if (isHarvestMoon(worldTime, false)) {
			return 1.0F;
		}

		if (isBlueMoon(worldTime, false)) {
			return 1.1F;
		}

		return phaseBrightness * 0.5F + 0.75F;
	}

	/**
	 * 是否白天（MITE {@code world.v()}，{@code abw.java:1681-1684}：{@code adjusted > 5000 && adjusted < 19000}）。
	 */
	public static boolean isDaytime(net.minecraft.world.level.Level level) {
		return !mite$isNight(level.getOverworldClockTime());
	}

	/**
	 * MITE 的「狂暴」状态（{@code qn.java:101} {@code isFrenzied}）：主世界 + 血月 + 夜晚。
	 *
	 * <p>出处：{@code abw.java:2340-2345}（{@code isBloodMoon(true)} 白天返回 false）。
	 */
	public static boolean isFrenzied(net.minecraft.world.level.Level level) {
		if (!level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) {
			return false;
		}

		return isBloodMoon(level.getOverworldClockTime())
				&& mite$isNight(level.getOverworldClockTime());
	}

	/**
	 * 夜晚（{@code !isDaytime}）。严格按 R196 原式与 int/余数语义：
	 * {@code unadjusted = (int)(tick % 24000)}（{@code abw:1639-1641}）→
	 * {@code adjusted = (unadjusted + 6000) % 24000}（{@code abw:1667-1669}）→
	 * 白天 = {@code adjusted > 5000 && adjusted < 19000}（{@code abw:1676-1679}，sunrise 5000/sunset 19000）。
	 * 即夜晚 = {@code adjusted <= 5000 || adjusted >= 19000}（含日内 23000）。
	 */
	private static boolean mite$isNight(long worldTime) {
		int unadjustedTimeOfDay = (int) (worldTime % TICKS_PER_DAY);
		int adjustedTimeOfDay = (unadjustedTimeOfDay + 6000) % 24000;
		boolean daytime = adjustedTimeOfDay > 5000 && adjustedTimeOfDay < 19000;
		return !daytime;
	}
}
