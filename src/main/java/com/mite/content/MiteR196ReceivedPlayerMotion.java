package com.mite.content;

/** Transient R196 jv:60-61 receipt state; never a persisted or accepted-motion history. */
public interface MiteR196ReceivedPlayerMotion {
    double mite$r196ReceivedMotionX();
    double mite$r196ReceivedMotionZ();
    void mite$r196ReceiveMotion(double x, double z);
}
