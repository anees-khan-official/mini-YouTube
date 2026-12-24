package com.videoplatform.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Identifies a video from its first bytes, never from its name alone. This is a header check;
 * FFmpeg decodes the whole file later during processing.
 */
public final class MediaTypeDetector {

    /** These use the same container as MP4 but are photos or audio. */
    private static final Set<String> NOT_VIDEO =
            Set.of("heic", "heix", "mif1", "msf1", "avif", "avis", "M4A ", "M4B ");

    public enum MediaType {
        MP4("video/mp4", "mp4"),
        MOV("video/quicktime", "mov"),
        THREE_GP("video/3gpp", "3gp"),
        WEBM("video/webm", "webm"),
        MKV("video/x-matroska", "mkv"),
        AVI("video/x-msvideo", "avi"),
        WMV("video/x-ms-wmv", "wmv"),
        FLV("video/x-flv", "flv"),
        MPEG("video/mpeg", "mpg"),
        MPEG_TS("video/mp2t", "ts"),
        OGG("video/ogg", "ogv");

        public final String mimeType;
        public final String extension;

        MediaType(String mimeType, String extension) {
            this.mimeType = mimeType;
            this.extension = extension;
        }
    }

    /** File name endings that may be uploaded. */
    private static final Set<String> EXTENSIONS = Set.of("mp4", "m4v", "mov", "3gp", "3g2", "webm",
            "mkv", "avi", "wmv", "flv", "mpg", "mpeg", "ts", "mts", "m2ts", "ogv");

    private MediaTypeDetector() {
    }

    public static boolean hasVideoExtension(String name) {
        return EXTENSIONS.contains(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT))
                && name.contains(".");
    }

    public static Optional<MediaType> detect(Path file) throws IOException {
        byte[] head;
        try (InputStream in = Files.newInputStream(file)) {
            head = in.readNBytes(400);
        }
        return Optional.ofNullable(identify(head));
    }

    private static MediaType identify(byte[] head) {
        String text = new String(head, StandardCharsets.ISO_8859_1);
        if (head.length >= 12 && text.startsWith("ftyp", 4)) {
            String brand = text.substring(8, 12);
            if (NOT_VIDEO.contains(brand)) {
                return null;
            }
            if (brand.startsWith("3g")) {
                return MediaType.THREE_GP;
            }
            return brand.equals("qt  ") ? MediaType.MOV : MediaType.MP4;
        }
        // Older QuickTime files have no "ftyp" block
        if (head.length >= 8 && (text.startsWith("moov", 4) || text.startsWith("mdat", 4)
                || text.startsWith("wide", 4))) {
            return MediaType.MOV;
        }
        if (starts(head, 0x1A, 0x45, 0xDF, 0xA3)) { // EBML: WebM or Matroska
            if (text.contains("webm")) {
                return MediaType.WEBM;
            }
            return text.contains("matroska") ? MediaType.MKV : null;
        }
        if (text.startsWith("RIFF") && text.startsWith("AVI ", 8)) {
            return MediaType.AVI;
        }
        if (starts(head, 0x30, 0x26, 0xB2, 0x75, 0x8E, 0x66, 0xCF, 0x11)) {
            return MediaType.WMV;
        }
        if (text.startsWith("FLV")) {
            return MediaType.FLV;
        }
        if (starts(head, 0, 0, 1, 0xBA) || starts(head, 0, 0, 1, 0xB3)) {
            return MediaType.MPEG;
        }
        // Transport streams repeat the byte 0x47 every 188 bytes (192 in camera .mts files)
        if (syncAt(head, 0, 188) || syncAt(head, 4, 192)) {
            return MediaType.MPEG_TS;
        }
        return text.startsWith("OggS") ? MediaType.OGG : null;
    }

    private static boolean syncAt(byte[] head, int first, int step) {
        return head.length > first + step && head[first] == 0x47 && head[first + step] == 0x47;
    }

    private static boolean starts(byte[] head, int... expected) {
        byte[] bytes = new byte[expected.length];
        for (int i = 0; i < expected.length; i++) {
            bytes[i] = (byte) expected[i];
        }
        return head.length >= bytes.length && Arrays.equals(head, 0, bytes.length, bytes, 0, bytes.length);
    }
}
