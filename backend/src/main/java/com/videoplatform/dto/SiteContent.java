package com.videoplatform.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

/**
 * The texts of the website that an admin can edit. A part that is null was never edited, and the
 * website then shows its built-in text.
 */
public record SiteContent(
        @Size(max = 30) String siteName,
        @Valid Hero hero,
        @Size(max = 60) List<@Valid Faq> faqs,
        @Size(max = 20) List<@Valid GuideSection> guide,
        @Valid Settings settings,
        @Size(max = 30) List<@Valid CategoryConfig> categories) {

    public static final SiteContent EMPTY = new SiteContent(null, null, null, null, null, null);

    /**
     * Switches of the website; null counts as on. permissions is the Roles & Permissions table: the keys are
     * like "COMMENT.USER", the value says whether that role may do it; a missing key is the built-in rule.
     */
    public record Settings(Boolean registrationOpen, Boolean uploadsOpen, @Size(max = 40) Map<String, Boolean> permissions) {

        public boolean registrationIsOpen() {
            return registrationOpen == null || registrationOpen;
        }

        public boolean uploadsAreOpen() {
            return uploadsOpen == null || uploadsOpen;
        }
    }

    /** A category shown with another name, or hidden from the chips and the upload form. */
    public record CategoryConfig(@NotBlank @Size(max = 30) String value, @Size(max = 40) String label, boolean hidden) {
    }

    /** The banner of the home page. */
    public record Hero(
            @Size(max = 40) String title1,
            @Size(max = 40) String title2,
            @Size(max = 80) String tagline,
            @Size(max = 30) String buttonText) {
    }

    public record Faq(@NotBlank @Size(max = 200) String question, @NotBlank @Size(max = 2000) String answer) {
    }

    public record GuideSection(
            @NotBlank @Size(max = 100) String title,
            @Size(max = 20) List<@NotBlank @Size(max = 500) String> steps) {
    }
}
