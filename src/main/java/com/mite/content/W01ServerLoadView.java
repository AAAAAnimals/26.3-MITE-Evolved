package com.mite.content;

/**
 * R196 {@code MinecraftServer.getLoadOnServer()} 的端口载体（供 {@code /load} 命令读取）。
 *
 * <p>canonical 定义（{@code reference/MITE-R196-cfr-full/net/minecraft/server/MinecraftServer.java}）：
 *
 * <pre>
 * :432  this.ms_taken_for_last_100_ticks = (int)((long)this.ms_taken_for_last_100_ticks
 *                                              + (System.currentTimeMillis() - system_ms_at_beginning_of_tick));
 * :433  if (this.w &gt;= 100) {
 * :434      int avg_ms_per_tick = this.getAverageTickTime();          // = ms_taken_for_last_100_ticks / 100
 * :435      this.ms_taken_for_last_100_ticks -= avg_ms_per_tick;      // 整数除法（截断）
 * :436  }
 * :445  getAverageTickTime() { return this.ms_taken_for_last_100_ticks / 100; }
 * :449  getLoadOnServer()   { return this.w &lt; 100 ? -1.0f : (float)this.ms_taken_for_last_100_ticks / 5000.0f; }
 * </pre>
 *
 * <p>即「最近 100 tick 的毫秒累加器」：每 tick 加上本 tick 的 {@code System.currentTimeMillis()} 差值，再在
 * 第 100 tick 之后每 tick 减去一次「平均 tick 毫秒（整数除法）」，从而以 {@code ms/5000} 作为负载比例（1.0 表示满载）。
 *
 * <p>实现落在 {@code R196ServerLoadMixin}（{@code @Mixin(MinecraftServer)}）。类名与注册行交主窗，
 * 未注册时本接口的 cast 会失败，因此命令侧用 {@code instanceof} 守卫并回落到 canonical 的
 * 「still being calculated」分支（{@code aa:113-114}）。
 */
public interface W01ServerLoadView {
	/**
	 * canonical {@code MinecraftServer.getLoadOnServer()}：tick 数 &lt; 100 时返回 {@code -1.0F}
	 * （命令侧会显示 "still being calculated"），否则返回 {@code ms_taken_for_last_100_ticks / 5000.0F}。
	 */
	float w01$getServerLoad();
}
