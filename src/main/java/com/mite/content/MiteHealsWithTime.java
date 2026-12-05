package com.mite.content;

/**
 * R196 {@code of.healsWithTime()}（自然回血通道）在端口里的承载接口。
 *
 * <p>canonical 事实：
 * <ul>
 *   <li>{@code of.java:2009-2011}（实体基类）{@code healsWithTime() { return !this.aM(); }}，
 *       其中 {@code aM() = aY() == oj.b}（亡灵）⇒ 默认「非亡灵才随时间回血」；</li>
 *   <li>覆写：{@code EntityFireElemental.java:155-157} 返回 {@code false}、
 *       {@code sb.java:137-139}（雪傀儡）返回 {@code false}、
 *       {@code EntityEarthElemental.java:315-317} 返回 {@code true}；</li>
 *   <li>消费点：{@code of.java:2034-2037}（端口 {@code R196LivingTimeHealMixin}）——
 *       每 {@code getTicksExistedWithOffset() % 1000 == 0} 且 {@code healsWithTime()} 时回 10% 最大生命。</li>
 * </ul>
 *
 * <p>为什么需要这个接口：现代 {@code isInvertedHealAndHarm()} 只覆盖 {@code #minecraft:undead}，
 * 而 R196 的三个覆写与该集合**不同源**（火元素/雪傀儡都不是亡灵却明确不回血，土元素是亡灵类却回血），
 * 所以必须有独立的覆写通道，否则端口会出现「火元素/雪傀儡回血」的偏差。
 *
 * <p>默认值（未实现本接口的实体）= {@code !isInvertedHealAndHarm()}，与 {@code of.java:2009-2011} 的 {@code !aM()} 同义。
 */
public interface MiteHealsWithTime {
	/** R196 {@code healsWithTime()}。 */
	boolean mite$healsWithTime();
}
