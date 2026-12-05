package com.mite.client;

/** Per-extracted-frame pixels; prevents render-thread reads of a newer client world. */
public interface MiteW10EndLightmapState {
    int[] mite$r196EndPixels();
    void mite$r196EndPixels(int[] pixels);
}
