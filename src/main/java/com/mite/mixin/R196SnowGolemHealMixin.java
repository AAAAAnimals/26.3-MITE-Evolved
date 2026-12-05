package com.mite.mixin;

import com.mite.content.MiteHealsWithTime;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import org.spongepowered.asm.mixin.Mixin;

/**
 * R196 {@code sb}（雪傀儡，{@code sb extends rv}）的 {@code healsWithTime()} 覆写。
 *
 * <p>canonical 事实：
 * <ul>
 *   <li>{@code sb.java:137-139} {@code public boolean healsWithTime() { return false; }}；</li>
 *   <li>{@code sb.java:110} 修复物品 {@code yc.aF} = {@code zd}(76) = 雪球；</li>
 *   <li>{@code apy.java:47-61}（雪块堆叠）三格雪生成 {@code new sb(...)}。</li>
 * </ul>
 *
 * <p>端口以现代 {@code SnowGolem} 承载雪傀儡（无独立子类），故用 mixin 追加接口实现，
 * 让 {@code R196LivingTimeHealMixin} 读到 {@code false}：雪傀儡不像 R196 那样「非亡灵就每 1000 tick 回 10% 血」。
 *
 * <p><b>未游戏验证</b>：仅静态比对（canonical 行号 + 端口接口实现），未上机。
 */
@Mixin(SnowGolem.class)
public abstract class R196SnowGolemHealMixin implements MiteHealsWithTime {
	@Override
	public boolean mite$healsWithTime() {
		return false;
	}
}
