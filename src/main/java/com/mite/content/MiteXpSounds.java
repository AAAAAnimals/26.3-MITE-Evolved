package com.mite.content;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * R196 经验音效（canonical {@code uf.addExperience:1785-1796}）：
 *
 * <pre>
 * suppress_healing = true;                                     // 端口已登记：升级不回补生命
 * if (amount &lt; 0) {
 *    if (!suppress_sound) this.q.playSoundAtEntity(this, "imported.random.level_drain");   // 音量 1.0 / 音高 1.0
 * } else if (amount &gt; 0) {
 *    this.p(amount);                                           // 计分（仅正量）
 *    if (!suppress_sound) this.q.a(this, "random.orb", 0.1F,
 *         0.5F * ((this.ab.nextFloat() - this.ab.nextFloat()) * 0.7F + 1.8F));            // **两次** 实体 RNG
 * }
 * </pre>
 *
 * <p><b>调用方静音语义（canonical 全量实核）</b>：R196 全库仅 4 处 {@code addExperience} 调用 ——
 * {@code ItemCoin:51}（铸币，{@code suppress_sound=true} ⇒ **静音**）、{@code oa:207}（经验球拾取，false）、
 * {@code wd:138}（拆币返还，false）、{@code uf:1778}（1 参重载，false）⇒ **只有铸币静音**。
 *
 * <p>{@code random.orb} = 现代 {@link net.minecraft.sounds.SoundEvents#EXPERIENCE_ORB_PICKUP}（同名音）；
 * {@code imported.random.level_drain} 取自 **R196 原包** {@code assets/minecraft/sound/imported/random/level_drain.ogg}
 * （端口字节拷贝至 {@code assets/mite/sounds/imported/random/level_drain.ogg}，见 {@code assets/mite/sounds.json}）。
 *
 * <p><b>登记（端口内部扣费）</b>：端口 {@code MiteCraftingTickMixin} 的 {@code getCraftingExperienceCost()} 扣费
 * **不是** canonical {@code addExperience} 调用点（canonical {@code wd.a(uf,ye):103-140} 只返还 coin 经验）
 * ⇒ 按「不新增 canonical 无据的音效」处理为静音，待核 R196 对应扣费入口。
 */
public final class MiteXpSounds {
	private MiteXpSounds() {
	}

	/** R196 {@code imported.random.level_drain}（原包字节拷贝进端口资源）。 */
	public static final SoundEvent LEVEL_DRAIN = SoundEvent.createVariableRangeEvent(
			Identifier.fromNamespaceAndPath("mite", "random.level_drain"));

	private static final ThreadLocal<Boolean> SUPPRESSED = ThreadLocal.withInitial(() -> Boolean.FALSE);

	/** canonical 调用方 {@code suppress_sound=true}（铸币）与证据未定的端口内部扣费：包住调用即静音。 */
	public static void withoutSound(Runnable action) {
		boolean previous = SUPPRESSED.get();
		SUPPRESSED.set(Boolean.TRUE);

		try {
			action.run();
		} finally {
			SUPPRESSED.set(previous);
		}
	}

	public static boolean soundSuppressed() {
		return SUPPRESSED.get();
	}
}
