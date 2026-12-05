package com.mite.mixin;

import com.mite.content.W01ServerLoadView;

import net.minecraft.server.MinecraftServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code MinecraftServer.getLoadOnServer():449-451} 的精确递推（{@code /load} 的数据源）。
 *
 * <p><b>待主窗注册</b>：需在 {@code mite-mod/src/main/resources/mite.mixins.json} 的 {@code mixins} 数组里加入
 * {@code "R196ServerLoadMixin"}（本类不做任何注册）。
 *
 * <p>canonical（{@code reference/MITE-R196-cfr-full/net/minecraft/server/MinecraftServer.java}）：
 *
 * <pre>
 * :380  long system_ms_at_beginning_of_tick = System.currentTimeMillis();   // tick 迭代起点（含收包）
 * :390  ++this.w;                                                          // tick 计数
 * :432  this.ms_taken_for_last_100_ticks = (int)((long)this.ms_taken_for_last_100_ticks
 *                                              + (System.currentTimeMillis() - system_ms_at_beginning_of_tick));
 * :433  if (this.w &gt;= 100) {
 * :434      int avg_ms_per_tick = this.getAverageTickTime();               // 整数除法：ms / 100
 * :435      this.ms_taken_for_last_100_ticks -= avg_ms_per_tick;
 * :436  }
 * :445  getAverageTickTime() { return this.ms_taken_for_last_100_ticks / 100; }
 * :449  getLoadOnServer()   { return this.w &lt; 100 ? -1.0f : (float)this.ms_taken_for_last_100_ticks / 5000.0f; }
 * </pre>
 *
 * <p>映射到 26.3（{@code reference/mc-26.3-src/net/minecraft/server/MinecraftServer.java}）：
 * <ul>
 *   <li>{@code system_ms_at_beginning_of_tick} ↔ {@code processPacketsAndTick:984-994} 的 HEAD（该方法是
 *       「收包 {@code packetProcessor.processQueuedPackets()} + {@code tickServer}」的同一括号，与 canonical
 *       的「迭代起点（收包之前）→ 迭代末尾」最接近）；</li>
 *   <li>{@code this.w} ↔ {@code getTickCount():1409-1410}（{@code tickCount} 在 {@code tickServer:959} 自增，
 *       即在会计之前完成自增，与 canonical {@code :390} 早于 {@code :433} 的顺序一致）；</li>
 *   <li>宿主 {@code tickServer:948-956} 有「空服暂停」提前返回分支——该分支不产生 tick（{@code tickCount} 不变），
 *       本 mixin 以「返回时 {@code tickCount} 未变化 ⇒ 不做会计」保持「每 tick 恰好一次」；R196 无此暂停分支，
 *       故不暂停时两者逐 tick 等价；</li>
 *   <li>时间源保持 {@code System.currentTimeMillis()}（canonical 原样），**不**换成宿主的
 *       {@code Util.getNanos()}／{@code getAverageTickTimeNanos()}：后者是纳秒滑动平均，递推式与截断语义都不同，
 *       属不可接受的近似。</li>
 * </ul>
 *
 * <p>数值语义逐点对齐：累加器是 {@code int}；每 tick 先 {@code (int)((long)累加器 + 本 tick 毫秒)}，再在
 * {@code tickCount >= 100} 时减一次 **整数** 平均（截断），最后 {@code /5000.0F}。这三处都不做四舍五入。
 */
@Mixin(MinecraftServer.class)
public abstract class R196ServerLoadMixin implements W01ServerLoadView {
	/** canonical {@code ms_taken_for_last_100_ticks}（int，可为负：截断减法会过冲）。 */
	@Unique private int w01$msTakenForLast100Ticks;
	/** canonical {@code system_ms_at_beginning_of_tick}。 */
	@Unique private long w01$tickStartMillis;
	/** 迭代起点时的 tick 计数，用于识别「空服暂停」这种不产生 tick 的路径。 */
	@Unique private int w01$tickCountAtStart = -1;

	@Inject(method = "processPacketsAndTick", at = @At("HEAD"))
	private void w01$beginTickMeasurement(boolean sprinting, CallbackInfo ci) {
		this.w01$tickStartMillis = System.currentTimeMillis();
		this.w01$tickCountAtStart = ((MinecraftServer) (Object) this).getTickCount();
	}

	@Inject(method = "processPacketsAndTick", at = @At("RETURN"))
	private void w01$finishTickMeasurement(boolean sprinting, CallbackInfo ci) {
		MinecraftServer self = (MinecraftServer) (Object) this;

		if (self.getTickCount() == this.w01$tickCountAtStart) {
			return; // 空服暂停分支：canonical 没有「不涨 w 的迭代」，此处同样不计。
		}

		this.w01$msTakenForLast100Ticks = (int) ((long) this.w01$msTakenForLast100Ticks
				+ (System.currentTimeMillis() - this.w01$tickStartMillis));

		if (self.getTickCount() >= 100) {
			int averageTickTime = this.w01$msTakenForLast100Ticks / 100;
			this.w01$msTakenForLast100Ticks -= averageTickTime;
		}
	}

	@Override
	public float w01$getServerLoad() {
		MinecraftServer self = (MinecraftServer) (Object) this;
		return self.getTickCount() < 100 ? -1.0F : (float) this.w01$msTakenForLast100Ticks / 5000.0F;
	}
}
