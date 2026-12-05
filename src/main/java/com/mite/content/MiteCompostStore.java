package com.mite.content;

/** 箱子 TE 的堆肥浮点状态存取（由 {@code ChestBlockEntityCompostMixin} 实现）。 */
public interface MiteCompostStore {
	float mite$getCompost();

	void mite$setCompost(float value);
}
