package com.mite.mixin;

import com.mite.content.MiteSunlightIgnition;
import com.mite.content.MiteWetTicks;

import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NF-009：R196 阳光自燃（{@code og.java:593-608} 的每 tick 抽检）在端口侧的 tick 挂点，并在同一点推进
 * {@code nn.ticks_since_last_wet}（{@code nn.java:527-531}）。
 *
 * <p><b>canonical 消费点与相对顺序</b>：自燃分支位于 {@code og.c()} 方法体内（下列为行号与语义，非源码逐字）——
 * <pre>
 * og:589-591   仅当 aN() &lt;= 0.0F 时第一次 super.c()（即死亡动画段；活体不会走这条）
 * og:593-608   自燃抽检：catchesFireInSunlight && v() && !g_() && !isWearingHelmet(true)
 *              && !isInRain() && !isSkyOvercast && T()，再取亮度、抽一次 nextFloat、复查见天
 * og:611       第二次 super.c()：实体主更新（of.c() → nn.c()，其中 nn:527-531 推进 ticks_since_last_wet）
 * og:612-619   looting 计数、ticks_disarmed--、tryPickUpItems()
 * </pre>
 * 活体（{@code aN() > 0}）的每 tick 有效顺序因此是：**先自燃抽检、后 {@code super.c()} 里的湿刻推进** ——
 * 抽检读到的是「上一 tick 结束时」的 {@code ticks_since_last_wet}（旧值 0/1/2 ⇒ 命中时只出蒸汽不点燃，
 * 3 及以上 ⇒ {@code nn.d(8)} 点燃）。若先推进再抽检，点燃会整整提前 1 tick（判据 0/1/2 与 3 的分界被移一位）。
 *
 * <p><b>宿主对照（{@code reference/mc-26.3-src/net/minecraft/world/entity/}）</b>：
 * <ul>
 *   <li>{@code Mob.java:344-349 public void tick() { super.tick(); if (!level.isClientSide && tickCount % 5 == 0) updateControlFlags(); }}；</li>
 *   <li>{@code LivingEntity.java:2750 tick()}：{@code :2751 super.tick()}
 *       （{@code Entity.tick()} → {@code Entity.baseTick()}，即 {@code nn.c()} 的等价段）→ {@code :2790 this.aiStep()}；</li>
 *   <li>{@code Mob.java:456 public void aiStep()}（{@code Mob} 自己声明，可作为 {@code @Inject} 目标），
 *       AI 目标选择与 {@code travel} 都在其体内或其后的 tick 段。</li>
 * </ul>
 * ⇒ 注入 {@code Mob.aiStep} 的 HEAD，落在 canonical「自燃抽检之后、位移与拾取之前」的同一窗口内；
 * 客户端由 {@link MiteSunlightIgnition#tickSunlightIgnition} 自行早退（canonical {@code og:593 !this.q.I}）。
 *
 * <p><b>湿刻推进的顺序依据（本类必须「先判定、后 tick」）</b>：{@code nn.java:527-531}
 * （{@code nn.c()} 内 {@code if (this.G()) ticks_since_last_wet = 0; else ticks_since_last_wet++;}）
 * 由 {@code og:611} 的 {@code super.c()} 驱动，位置在自燃抽检（{@code og:593-608}）**之后**；
 * 26.3 的 {@code Entity.baseTick()} 不持有该计数器，所以本类在 {@code aiStep} HEAD 里
 * 必须先让 {@link MiteSunlightIgnition#tickSunlightIgnition} 读旧值，再调 {@link MiteWetTicks#tick}
 * 推进到「本 tick 结束」的状态，这样下一次抽检读到的值与 canonical 同相位。
 *
 * <p>本类只持有注入点，不含任何静态状态与静态工具方法；谓词/亮度表/雨判定全在
 * {@link MiteSunlightIgnition}，湿刻计数全在 {@link MiteWetTicks}。
 */
@Mixin(Mob.class)
public abstract class R196SunlightIgnitionMixin {
	@Inject(method = "aiStep", at = @At("HEAD"))
	private void mite$r196SunlightIgnition(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		// 顺序 = canonical：先抽检（读上一 tick 的湿刻旧值），再推进湿刻（og:611 → nn:527-531）。
		MiteSunlightIgnition.tickSunlightIgnition(self);
		MiteWetTicks.tick(self);
	}
}
