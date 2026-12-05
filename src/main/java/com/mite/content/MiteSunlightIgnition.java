package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * R196 阳光自燃链（{@code og.getChanceOfCatchingFireFromSunlightThisTick:565-585}、
 * {@code og.c:593-608} 的自燃分支、{@code tm.isValidLightLevel:189-191} 的刷怪门）在端口侧的谓词与执行体。
 *
 * <p>载体划分：{@link #tickSunlightIgnition} 由 {@code R196SunlightIgnitionMixin} 注入 {@code Mob.aiStep} 的 HEAD
 * 调用；本类不注册任何 tick，也不持有实体状态（唯一的状态是 {@link MiteWetTicks} 的
 * {@code ticks_since_last_wet}）。
 *
 * <p>canonical 逐条依据：
 * <ul>
 *   <li>{@code og.java:1598-1600}：{@code public boolean catchesFireInSunlight() { return this.aM(); }}
 *       = {@code of.java:589-591 aM() = this.aY() == oj.b}（生物类别 undead）。</li>
 *   <li>{@code tn.java:198-201}：骷髅系覆写 {@code catchesFireInSunlight() = false}。</li>
 *   <li>{@code of.java:253-255}：{@code g_() = false}（EntityLiving 基类）；唯一覆写 {@code nk.java:93-95}
 *       = {@code b() < 0}，而 {@code nk}（软体动物基类，子类 {@code rp}/{@code ub}）不可能是 undead ⇒ 本链中该项恒为假。</li>
 *   <li>{@code of.java:1313-1316 isWearingHelmet(boolean include_non_armor)}：
 *       {@code getHelmet() != null && (include_non_armor || helmet.b() instanceof wh)}；自燃链传 {@code true}
 *       ⇒ **只要求头盔槽非空**，不要求是护甲或可附魔。</li>
 *   <li>{@code nn.java:2527-2529 isInRain() = this.q.isInRain(x, y, z)}，{@code abw.java:5308-5315}：
 *       {@code (acq.G != 0.0F || 血月) && !acq.isFreezing()} 且 {@code l(x,y,z)} 且 {@code h(x,z) <= y}。</li>
 *   <li>{@code nn.java:1959-1961 T() = !this.M}（未死亡）；{@code abw.v:1676-1679} 白昼判定
 *       （端口 {@link MiteMoon#isDaytime(Level)}）；{@code abw.isSkyOvercast:5334-5341}
 *       （端口 {@link MiteR196Weather#isSkyOvercast}）。</li>
 *   <li>{@code nn.java:1478-1491 d(float)}（亮度）：{@code x = ls.c(u)、z = ls.c(w)}；{@code q.f(x, 0, z)} 为真时
 *       {@code y = ls.c(v - N + (bbox.maxY - bbox.minY) * 0.66)}，返回 {@code this.q.q(x, y, z)}，否则 0。</li>
 *   <li>{@code abw.java:1635-1637 q(x,y,z) = this.t.h[this.n(x, y, z)]}；{@code abw.java:1366-1368 n() = b(..., true)}，
 *       {@code b()} 的常规路径（{@code abw:1404-1415}）取区块光照值（雨天/雷暴扣除由
 *       {@code skylight_subtracted} 决定）；光照→亮度表见
 *       {@code aei.java:57-69}（{@code h[i] = (1 - f) / (f * 3 + 1) * (1 - ambient) + ambient}，
 *       {@code f = 1 - i / 15}，且 {@code 0 < i < 15} 时再减 {@code 0.001 * (15 - i)}）。</li>
 *   <li>{@code og.java:565-585}（概率版，含客户端报错分支）与 {@code og.java:593-608}（执行版，
 *       含 {@code ticks_since_last_wet < 3 ⇒ causeQuenchEffect()}）。</li>
 *   <li>{@code tm.java:189-191}：{@code if (e.came_from_spawner) { return e.getChanceOfCatchingFireFromSunlightThisTick() == 0.0F; }}。</li>
 * </ul>
 *
 * <p>平台边界（已登记，见 {@code reviews/offline-fix-20261026/W05/results-034.json} 与
 * {@code F-sunburn-spawner-gate.md}）：
 * <ul>
 *   <li>26.3 没有 {@code lightBrightnessTable}，本类按 {@code aei:57-69} 自算 16 项表，光照值取
 *       {@code LevelReader.getMaxLocalRawBrightness}（{@code LevelReader.java:148-160} =
 *       {@code max(sky - getSkyDarken(), block)}，与 {@code abw.n()} 同式）。</li>
 *   <li>canonical {@code nn:1484-1486} 的 {@code ignore_rain_and_thunder_for_next_BLV}（无降雨生物群系里
 *       不扣雨雷光照）在现代无对应物：26.3 天空光存储本身不因雨变暗，{@code getSkyDarken()} 只来自
 *       {@code EnvironmentAttributes.SKY_LIGHT_LEVEL}（{@code Level.java:734}）。</li>
 *   <li>{@code isInRain} 的 {@code acq.G != 0 && !acq.isFreezing()} 用现代
 *       {@code Biome.getPrecipitationAt(pos, seaLevel) == Precipitation.RAIN} 表达（{@code Biome.java:103}），
 *       并保留血月项（{@link MiteMoon#isBloodMoon(long)}）。</li>
 * </ul>
 */
public final class MiteSunlightIgnition {
	/** {@code aei.java:57-69} 的 16 项亮度表；{@code ambient = aei:58 var1 = 0.0F}（主世界）。 */
	private static final float[] LIGHT_BRIGHTNESS_TABLE = buildLightBrightnessTable(0.0F);

	private MiteSunlightIgnition() {
	}

	/** {@code og:593-608}：每 tick 一次的自燃执行体（服务端）。 */
	public static void tickSunlightIgnition(Mob mob) {
		if (mob.level().isClientSide()) {
			return;
		}
		if (!catchesFireInSunlight(mob) || !MiteMoon.isDaytime(mob.level()) || isWearingHelmet(mob)
				|| isInRain(mob) || !mob.isAlive()) {
			return;
		}
		Level level = mob.level();
		int x = Mth.floor(mob.getX());
		int z = Mth.floor(mob.getZ());
		int headY = Mth.floor(mob.getY() + mob.getBbHeight());
		if (MiteR196Weather.isSkyOvercast(level, x, z)) {
			return;
		}
		float brightness = brightness(mob);
		if (brightness <= 0.5F) {
			return;
		}
		// og:602：先抽一次 nextFloat，再复查见天（顺序不可换）。
		// og:597 的门里没有 q.l（只有地形/头盔/雨/阴天/存活），所以「亮度 > 0.5 但头部不见天」
		// 这一态在 canonical 仍然消耗一次随机 —— 这里同样不能把 canSeeSky 提前成早退。
		if (mob.getRandom().nextFloat() * 30.0F < (brightness - 0.4F) * 2.0F
				&& MiteAiWorld.canSeeSky(level, new BlockPos(x, headY, z))) {
			if (MiteWetTicks.since(mob) < 3) {
				causeQuenchEffect(mob);
			} else {
				MiteMobAttack.ignite(mob, 8);
			}
		}
	}

	/**
	 * {@code og:1598-1600 + of:589-591 + tn:198-201 + tr:97-98}：亡灵（{@code aY()==oj.b}）白天自燃，
	 * **唯一的覆写者是僵尸猪人**。
	 *
	 * <p><b>MOB-AUDIT 修复（2026-10-29，原判 DIFF×2）</b>：
	 * <ul>
	 *   <li>{@code tn.java} 是 **PigZombie**（僵尸猪人，207 行），其 {@code :198-201} 覆写
	 *       {@code catchesFireInSunlight()} 为 {@code false}（下界怪不烧）。旧代码把 {@code tn} 误当骷髅基类，
	 *       于是「排除全部 {@code AbstractSkeleton}、却放行僵尸猪人」，两个方向同时错。</li>
	 *   <li>{@code tr.java:97-98} 骷髅 {@code aY(){return oj.b;}} 且未覆写 ⇒ 骷髅族（含
	 *       longdead/longdead_guardian/skeleton_lord/ancient_skeleton_lord 等 MITE 自定义类型）**应当自燃**。</li>
	 * </ul>
	 */
	public static boolean catchesFireInSunlight(Mob mob) {
		// tn:198-201：僵尸猪人显式覆写为 false（下界怪不烧）。
		if (mob instanceof net.minecraft.world.entity.monster.zombie.ZombifiedPiglin) {
			return false;
		}
		return mob.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD);
	}

	/** {@code of:1313-1316 isWearingHelmet(true)}：头盔槽非空即可（不判护甲/可附魔）。 */
	public static boolean isWearingHelmet(LivingEntity entity) {
		return !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
	}

	/** {@code nn:2527-2529 + abw:5308-5315}：当前列是「雨」而不是「雪」，且见天、降水高度不高于脚部。 */
	public static boolean isInRain(LivingEntity entity) {
		Level level = entity.level();
		if (!MiteR196Weather.isPrecipitating(level)) {
			return false;
		}
		int x = Mth.floor(entity.getX());
		int y = Mth.floor(entity.getY());
		int z = Mth.floor(entity.getZ());
		BlockPos pos = new BlockPos(x, y, z);
		// 26.3 没有 Level.getDayTime()：一天内时间由 WorldClocks 提供，
		// Level.getOverworldClockTime() 即 canonical 的 abw 总世界时间（见 MiteMoon:143 同款用法）。
		boolean bloodMoon = MiteMoon.isBloodMoon(level.getOverworldClockTime());
		boolean raining = bloodMoon
				|| level.getBiome(pos).value().getPrecipitationAt(pos, level.getSeaLevel()) == Biome.Precipitation.RAIN;
		if (!raining) {
			return false;
		}
		if (!MiteAiWorld.canSeeSky(level, pos)) {
			return false;
		}
		return MiteAiWorld.precipitationHeight(level, x, z) <= y;
	}

	/**
	 * {@code og:565-585}：本次 tick 的自燃概率（服务端专用；客户端按 canonical 返回 0 —— canonical 走
	 * {@code atv.setErrorMessage(...)} 而非抛异常）。
	 */
	public static float chanceOfCatchingFireFromSunlightThisTick(Mob mob) {
		Level level = mob.level();
		if (level.isClientSide()) {
			return 0.0F;
		}
		if (!catchesFireInSunlight(mob) || !MiteMoon.isDaytime(level) || isWearingHelmet(mob) || isInRain(mob)
				|| !mob.isAlive()) {
			return 0.0F;
		}
		int x = Mth.floor(mob.getX());
		int z = Mth.floor(mob.getZ());
		int headY = Mth.floor(mob.getY() + mob.getBbHeight());
		if (!MiteAiWorld.canSeeSky(level, new BlockPos(x, headY, z))) {
			return 0.0F;
		}
		float brightness = brightness(mob);
		if (brightness <= 0.5F) {
			return 0.0F;
		}
		return (brightness - 0.4F) * 2.0F / 30.0F;
	}

	/** {@code tm:189-191}：刷怪笼出生的生物，合法光照 = 自燃概率为 0。 */
	public static boolean isValidLightLevel(Mob mob) {
		if (mob.getAttached(MiteAttachments.SPAWNER_ORIGIN) != null) {
			return chanceOfCatchingFireFromSunlightThisTick(mob) == 0.0F;
		}
		return true;
	}

	/** {@code nn:1478-1491 d(float)}：{@code table[q.n(x, floor(y + 高度*0.66), z)]}。 */
	public static float brightness(LivingEntity entity) {
		Level level = entity.level();
		int x = Mth.floor(entity.getX());
		int z = Mth.floor(entity.getZ());
		if (!level.hasChunkAt(new BlockPos(x, 0, z))) {
			return 0.0F;
		}
		double verticalExtent = (entity.getBoundingBox().maxY - entity.getBoundingBox().minY) * 0.66D;
		// canonical nn:1483 减的是 nn:39 的 N（yOffset），默认 0.0F、只有骑乘路径会改；
		// 26.3 没有 Entity.getYOffset()（只有 EntityType.getYOffset 的出生用静态助手），
		// 而自燃链只作用于未骑乘的 undead mob ⇒ 取 0.0 与 canonical 等价（已登记 not_changed）。
		int y = Mth.floor(entity.getY() + verticalExtent);
		int lightValue = level.getMaxLocalRawBrightness(new BlockPos(x, y, z));
		return LIGHT_BRIGHTNESS_TABLE[Mth.clamp(lightValue, 0, 15)];
	}

	/** {@code nn:1231-1233 causeQuenchEffect() = entityFX(steam_with_hiss)}。 */
	private static void causeQuenchEffect(Mob mob) {
		if (mob.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
			MiteEntityFX.steamWithHiss(serverLevel, mob);
		}
	}

	/** {@code aei.java:57-69}：16 项亮度表（含 {@code 0.001 * (15 - i)} 的逐级削顶）。 */
	private static float[] buildLightBrightnessTable(float ambient) {
		float[] table = new float[16];
		for (int level = 0; level <= 15; level++) {
			float inverse = 1.0F - level / 15.0F;
			table[level] = (1.0F - inverse) / (inverse * 3.0F + 1.0F) * (1.0F - ambient) + ambient;
			if (level > 0 && level < 15) {
				float extraDropOff = 0.001F * (15 - level);
				if (extraDropOff > 0.0F) {
					table[level] -= extraDropOff;
				}
			}
		}
		return table;
	}
}
