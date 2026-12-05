package com.mite.content;

/**
 * R196 女巫诅咒随机种子（{@code tv:32,47}：{@code curse_random_seed = new Random().nextInt()}）的载体接口。
 *
 * <p>由 {@code com.mite.mixin.R196WitchCurseMixin} 在 {@code Witch} 上实现（字段与初始值仍在 {@code Witch}
 * 的构成期生成），供只读/持久化/结算等在不同声明类（{@code Raider}／{@code Mob}）上挂载的 mixin 取用。
 */
public interface MiteWitchCurseHolder {
	int mite$getCurseRandomSeed();

	void mite$setCurseRandomSeed(int seed);
}
