package com.mite.content;

/**
 * Shared R196 ro hanging state used by Bat AI and aci:79-97 birth placement.
 * Implemented by the existing Bat mixin; the support predicate is shared, but its
 * modern cube/flat-face adaptation still has a recorded source-parity remainder.
 */
public interface MiteBatHanging {
	/** ro:157-167: test an arbitrary ceiling block without changing position or state. */
	boolean mite$canHangFromBlock(int x, int y, int z);

	/** ro:25-29: server-only write of the same synchronized hanging-block Y, narrowing to short. */
	void mite$setBlockHangingFromY(int y);

	/** ro:366-367: mark the same flag used by the initial/repeat AI RNG gate and NBT. */
	void mite$setInitialHangAttempted();
}
