package com.mite.content;

/**
 * R196 {@code tv:31} {@code private boolean has_summoned_wolves} 的持久化访问口。
 *
 * <p>canonical {@code tv:307-309}：仅在 true 时写入 NBT；{@code tv:317} 读回（缺省 false）。
 * 由 {@code WitchSummonWolvesMixin} 在 {@code Witch} 上实现；{@code R196WitchSummonSaveMixin}
 * 以该接口为门（同 {@code MiteWitchCurseHolder} 的既有范式）。
 */
public interface MiteWitchSummonHolder {
	boolean mite$hasSummonedWolves();

	void mite$setHasSummonedWolves(boolean value);
}
