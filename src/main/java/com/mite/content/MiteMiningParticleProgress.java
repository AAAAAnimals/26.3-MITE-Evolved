package com.mite.content;

/** R196 atv:1049-1064: a persistent fraction and at most one particle per call. */
public final class MiteMiningParticleProgress {
    private float progress;

    public boolean advance(float damage) {
        if (!(damage > 0.0F)) return false;
        float rate = damage * 80.0F;
        progress += rate;
        if (progress < 1.0F) return false;
        progress = rate < 1.0F ? progress - 1.0F : 0.0F;
        return true;
    }
}
