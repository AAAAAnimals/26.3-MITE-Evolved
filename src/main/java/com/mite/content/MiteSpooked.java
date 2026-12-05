package com.mite.content;

/**
 * R196 {@code og.spooked_until}（{@code og.java:29}）+ {@code isSpooked():1420-1425}：被爆炸或受惊同类
 * 惊吓的计时状态。现代映射到 {@code Mob}（{@code og} = Mob 基类）。
 *
 * <p>语义：{@code spooked_until > world.time} 时视为「受惊」；读取时若已过期则清零。受惊是
 * {@code EntityAIFleeAttackerOrPanic} 的恐慌来源之一（{@code isPanicking():19-25}）。</p>
 *
 * <p>传播源：<ul>
 *   <li>爆炸：{@code abr:201-205} 对爆炸盒内每只家畜 {@code spooked_until = world.time + 400 + nextInt(400)}；</li>
 *   <li>同类：{@code EntityLivestock:277-291} 逃跑/受惊的家畜每 20 tick 使 8×4×8 内可见且可寻路的同类受惊，
 *       并置 {@code has_been_spooked_by_other_animal}；{@code :273-275} 每 4000 tick 复位该标记。</li>
 * </ul></p>
 */
public interface MiteSpooked {
	long mite$getSpookedUntil();

	void mite$setSpookedUntil(long value);

	/** R196 {@code og.isSpooked():1420-1425}：过期则清零并返回 false。 */
	boolean mite$isSpooked();

	boolean mite$hasBeenSpookedByOtherAnimal();

	void mite$setSpookedByOtherAnimal(boolean value);
}
