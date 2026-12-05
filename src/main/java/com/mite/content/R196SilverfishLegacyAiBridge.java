package com.mite.content;

/**
 * duck interface（{@code R196SilverfishLegacyAiMixin} 实现），供
 * {@code MiteSilverfishLegacyAiGoal} 读写普通蠹虫的 aC 攻击冷却与仙人掌打点
 * （canonical 字段：{@code EntityLivingBase.aC}、{@code on.last_tick_harmed_by_cactus}）。
 */
public interface R196SilverfishLegacyAiBridge {
	int mite$getLegacyAttackCooldown();

	void mite$setLegacyAttackCooldown(int value);

	long mite$getLastCactusHarmTick();

	/**
	 * canonical {@code tq.bl():159-165} 收尾（{@code !bM() ⇒ j==null ? bK() : j=null}）。
	 *
	 * <p><b>调用时机（忠实性要求）</b>：canonical 次序是 {@code tq.bl:116 super.bl()}（= {@code on.bl}）
	 * → {@code :117-157} 受击唤醒计数递减 + infested-stone 扫描 → {@code :159-165} 本收尾。
	 * 端口把「递减 + 扫描」放在 {@code R196SilverfishAttributesMixin#customServerAiStep}（现代
	 * {@code Mob.serverAiStep()} 内、{@code goalSelector.tick()} 之后），因此本收尾必须由该处
	 * **在扫描之后**调用（{@code Goal} 内不再自行调用），否则尾巴会早于扫描执行
	 * ⇒ 与 canonical 的同 tick 次序及 RNG 相对顺序都不符。
	 */
	void mite$runLegacyAiTail();
}
