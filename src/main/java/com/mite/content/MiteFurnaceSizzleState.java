package com.mite.content;

/**
 * canonical {@code vp.b:65-80} 的**每容器**sizzle 状态入口。
 *
 * <p>canonical 的 {@code prevent_sizzle_sound} / {@code sizzle_sound_cooldown} 是 {@code uy}
 * （容器）实例字段 ⇒ 每个打开熔炉的观看者各持一份；端口同构：状态由
 * {@code AbstractFurnaceMenuMixin} 的 {@code @Unique} 字段承载，驱动点 =
 * {@code AbstractContainerMenu.broadcastChanges()}（= canonical {@code uy.b()}，见
 * {@code MiteFurnaceSizzleMixin}）。
 */
public interface MiteFurnaceSizzleState {
	/** canonical {@code vp.b:65-80}（{@code uy.b()}）。 */
	void mite$furnaceSizzleTick();
}
