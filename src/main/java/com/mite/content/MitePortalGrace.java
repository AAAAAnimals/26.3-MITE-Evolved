package com.mite.content;

/** R196 jv.portal_grace_ticks: temporary pickup immunity after a dimension transfer. */
public interface MitePortalGrace {
	boolean mite$isPortalGraceActive();

	/** ka:1068-1069: client destination chunk is ready; never extend the remaining grace. */
	void mite$confirmPortalArrival();
}
