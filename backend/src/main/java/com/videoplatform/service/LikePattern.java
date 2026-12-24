package com.videoplatform.service;

import java.util.Locale;

final class LikePattern {

    private LikePattern() {
    }

    /** "Contains" pattern for LIKE; % and _ typed by the user are searched as normal characters. */
    static String contains(String query) {
        String text = query.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + text + "%";
    }
}
