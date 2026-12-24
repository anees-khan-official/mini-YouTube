package com.videoplatform.entity;

/**
 * Shorts are videos under one minute. A video whose length is not known yet counts as LONG.
 */
public enum VideoLength {
    SHORT(0, 60), LONG(60, Long.MAX_VALUE);

    public final long from;
    public final long below;

    VideoLength(long from, long below) {
        this.from = from;
        this.below = below;
    }
}
