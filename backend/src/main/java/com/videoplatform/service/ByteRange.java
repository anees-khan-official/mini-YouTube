package com.videoplatform.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The part of a file asked for by an HTTP Range header (RFC 9110). Both ends are inclusive. */
public record ByteRange(long start, long end) {

    private static final Pattern SINGLE = Pattern.compile("(\\d*)-(\\d*)");

    public static class Unsatisfiable extends RuntimeException {
    }

    public long length() {
        return end - start + 1;
    }

    /**
     * Returns null when the whole file should be sent: no header, a unit other than bytes,
     * or several ranges at once (which a server may ignore).
     */
    public static ByteRange parse(String header, long size) {
        if (header == null || !header.regionMatches(true, 0, "bytes=", 0, 6)) {
            return null;
        }
        String spec = header.substring(6).trim();
        if (spec.contains(",")) {
            return null;
        }
        Matcher m = SINGLE.matcher(spec);
        if (!m.matches() || (m.group(1).isEmpty() && m.group(2).isEmpty())) {
            throw new Unsatisfiable();
        }
        try {
            long start;
            long end = size - 1;
            if (m.group(1).isEmpty()) { // "-500": the last 500 bytes
                long suffix = Long.parseLong(m.group(2));
                if (suffix == 0) {
                    throw new Unsatisfiable();
                }
                start = Math.max(size - suffix, 0);
            } else {
                start = Long.parseLong(m.group(1));
                if (!m.group(2).isEmpty()) {
                    end = Math.min(Long.parseLong(m.group(2)), size - 1);
                }
            }
            if (start >= size || start > end) {
                throw new Unsatisfiable();
            }
            return new ByteRange(start, end);
        } catch (NumberFormatException e) {
            throw new Unsatisfiable();
        }
    }
}
