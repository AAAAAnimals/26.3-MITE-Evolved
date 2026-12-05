package com.mite.mixin;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatsCounter;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 访问 {@code StatsCounter.stats}（26.3 {@code StatsCounter.java:9 protected final Object2IntMap<Stat<?>> stats}）。
 *
 * <p>用途（P0#5 H1）：{@code ServerStatsCounter.toJson} 序列化时需**剔除 holder 不可解析的统计条目**
 * （被移除的 entity_type 等）⇒ 见 {@link R196StatsToleranceMixin}。字段声明在**超类** {@code StatsCounter}
 * ⇒ mixin 类不可直接访问（沿用本仓 `handlePortal` P0 教训：{@code @Shadow} 只解析目标类自身成员）⇒ accessor 接口。
 */
@Mixin(StatsCounter.class)
public interface R196StatsCounterAccessor {
	@Accessor("stats")
	Object2IntMap<Stat<?>> mite$stats();
}
