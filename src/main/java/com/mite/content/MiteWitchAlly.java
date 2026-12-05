package com.mite.content;

/**
 * R196 {@code sf.is_witch_ally}（{@code sf:11/103/115/606-608}）与「玩家敌对」状态
 * （{@code sf:9-10/82-90/101-102/113-114}）的端口接入点。
 *
 * <p>由 {@code R196WolfHostilityMixin}（{@code @Mixin(Wolf.class)}）实现；
 * 置位点 = {@code WitchSummonWolvesMixin}（canonical {@code tv:189 wolf.setWitchAlly()}）。
 */
public interface MiteWitchAlly {
	/** canonical {@code sf:606-608 setWitchAlly()}：女巫盟友标记（恒敌对 + 永不 despawn）。 */
	void mite$setWitchAlly();

	/** canonical {@code sf:11 is_witch_ally}。 */
	boolean mite$isWitchAlly();

	/** canonical {@code sf:88-90 isHostileToPlayers()}。 */
	boolean mite$isHostileToPlayers();

	/** canonical {@code sf:82-86 setHostileToPlayers(boolean)}。 */
	void mite$setHostileToPlayers(boolean value);

	/** canonical {@code sf:74-79 getTargetCountdown()}（0..800）。 */
	int mite$getTargetCountdown();

	/** canonical {@code sf:66-72 setTargetCountdown(int)}（clamp 0..800）。 */
	void mite$setTargetCountdown(int value);

	/** canonical {@code sf:301-303 startTargetCountdown()} = {@code 800 + nextInt(100) - nextInt(100)}。 */
	void mite$startTargetCountdown();

	/** canonical {@code sf:193-199}：每 tick 由「是否有目标」同步的 {@code is_attacking}（服务端状态）。 */
	boolean mite$isAttacking();

	/** canonical {@code sf:481-488 setIsAttacking(boolean)}（服务端；canonical 在变更时同步 DataWatcher）。 */
	void mite$setIsAttacking(boolean value);

	/** canonical {@code sf:587-589 looksAngry()} = {@code isAttacking() && !isTamed() || isHostileToPlayers()}。 */
	boolean mite$looksAngry();

	/** canonical {@code sf:581-585 onFleeing()}：开始逃跑 ⇒ 解除对玩家敌对 + 清目标。 */
	void mite$onFleeing();
}
