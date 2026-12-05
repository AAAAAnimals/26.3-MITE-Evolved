package com.mite.content;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * R196 {@code nn.ticks_since_last_wet}（{@code nn.java:90}）在端口侧的旁路载体。
 *
 * <p>本类只做「计数器」这一件事，不改 {@code Entity}/{@code LivingEntity} 的任何字段；写入/读取
 * 全部走静态表 {@link #COUNTERS}（按实体弱引用，实体回收即消失），因此进程重启后归零——canonical
 * 该字段本身也不落盘（{@code nn} 的 NBT 写入段没有它），语义一致。
 *
 * <p>canonical 逐条依据：
 * <ul>
 *   <li>{@code nn.java:90}：{@code int ticks_since_last_wet;}——初值 0（Java 字段默认）。</li>
 *   <li>{@code nn.java:527-531}（{@code nn.c()} = 实体每 tick 更新）：
 *       {@code if (this.G()) { this.ticks_since_last_wet = 0; } else { this.ticks_since_last_wet++; }}
 *       ——受潮则清零，否则加一，**没有上限**。</li>
 *   <li>{@code nn.java:1402}（{@code nn.I()} 的水扫描命中分支内）：同样把
 *       {@code ticks_since_last_wet} 置 0。本类用 {@link #isWet} 里同一次
 *       {@link MiteFluidQuery#scanWater} 覆盖该语义（扫描命中即 {@link #markWet}）。</li>
 *   <li>{@code nn.java:1364-1366}：{@code public boolean G() { return this.ae || this.q.F(x, y, z) || this.q.F(x, y + this.P, z); }}
 *       ——{@code ae} 是材质水扫描标志（{@code nn:1386-1407 I()}），两个 {@code abw.F} 采样分别在脚部与
 *       {@code 脚 + P}（{@code P} = 实体高度）。</li>
 * </ul>
 *
 * <p>两个 {@code abw.F} 采样在端口侧就是 {@link MiteR196Weather#precipitatesAt}（其 javadoc 已标注
 * {@code abw.F:5317-5332}）；{@code ae} 用 {@link MiteFluidQuery#scanWater} + {@link MiteFluidQuery#skewedWaterBox}
 * 表达，而不是宿主 {@code Entity.isInWater()}——后者是流体态口径，会把 26.3 的 waterlogged 方块也算成水，
 * 与 1.6.4「方块材质 = 水」（{@code abw.java:2938-2941}）不一致。
 *
 * <p>调用约定：{@link #tick(LivingEntity)} 每个实体每 tick 调一次（端口当前唯一调用点是
 * {@code R196SunlightIgnitionMixin} 在 {@code Mob.aiStep} 的 HEAD，见该类的注入点论证）；
 * 其它消费者（如 W09 的潮湿度链）可直接读 {@link #since}。
 */
public final class MiteWetTicks {
	private static final Map<LivingEntity, int[]> COUNTERS = new WeakHashMap<>();

	/** 数组下标：0 = {@code ticks_since_last_wet} 计数。 */
	private static final int COUNT = 0;

	private MiteWetTicks() {
	}

	/** {@code nn.ticks_since_last_wet} 当前值；未登记过（从未 tick）视为 canonical 初值 0。 */
	public static int since(LivingEntity entity) {
		synchronized (COUNTERS) {
			int[] counter = COUNTERS.get(entity);
			return counter == null ? 0 : counter[COUNT];
		}
	}

	/** {@code nn:528} / {@code nn:1402}：受潮 ⇒ 计数清零。 */
	public static void markWet(LivingEntity entity) {
		synchronized (COUNTERS) {
			counter(entity)[COUNT] = 0;
		}
	}

	/** 移除实体的计数（实体卸载/重生时调用；未登记则无操作）。 */
	public static void reset(LivingEntity entity) {
		synchronized (COUNTERS) {
			COUNTERS.remove(entity);
		}
	}

	/** {@code nn:527-531}：每 tick 一次——受潮清零，否则加一。 */
	public static void tick(LivingEntity entity) {
		if (isWet(entity)) {
			markWet(entity);
			return;
		}
		synchronized (COUNTERS) {
			counter(entity)[COUNT]++;
		}
	}

	/** {@code nn:1364-1366 G()}：材质水命中，或脚部 / 脚 + 高度两处列级降水命中。 */
	public static boolean isWet(net.minecraft.world.entity.Entity entity) {
		if (isInWaterMaterial(entity)) {
			return true;
		}
		Level level = entity.level();
		int x = Mth.floor(entity.getX());
		int z = Mth.floor(entity.getZ());
		if (MiteR196Weather.precipitatesAt(level, x, Mth.floor(entity.getY()), z)) {
			return true;
		}
		return MiteR196Weather.precipitatesAt(level, x, Mth.floor(entity.getY() + entity.getBbHeight()), z);
	}

	/**
	 * {@code nn:1368 H()} = {@code this.ae}：包围盒按材质判**水**（{@code MiteFluidQuery.scanWater} 与
	 * {@code abw:2938-2941} 的「方块材质 == akc.h」同口径，waterlogged 方块不算水）。
	 */
	public static boolean isInWaterMaterial(net.minecraft.world.entity.Entity entity) {
		return MiteFluidQuery.scanWater(MiteFluidQuery.skewedWaterBox(entity), entity, entity.level(), false);
	}

	private static int[] counter(LivingEntity entity) {
		return COUNTERS.computeIfAbsent(entity, key -> new int[1]);
	}
}
