package com.mite.client;

/** R196 bhm:24-41：tr.bV()==1（下界型）渲染标志，挂在 SkeletonRenderState 上。 */
public interface MiteWitherSkeletonState {
	boolean mite$isWitherType();

	void mite$setWitherType(boolean wither);
}