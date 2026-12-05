package com.mite.content;

/** R196 骷髅类型（{@code tr.getRandomSkeletonType}）的跨 mixin 持有者（字段挂在 {@code Mob} 上，保证安全）。 */
public interface MiteSkeletonTypeHolder {
	int mite$getSkeletonType();

	void mite$setSkeletonType(int type);
}
