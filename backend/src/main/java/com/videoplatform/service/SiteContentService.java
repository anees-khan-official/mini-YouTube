package com.videoplatform.service;

import com.videoplatform.dto.SiteContent;
import com.videoplatform.dto.SiteContent.Faq;
import com.videoplatform.dto.SiteContent.GuideSection;
import com.videoplatform.dto.SiteContent.Hero;
import com.videoplatform.entity.SiteSetting;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.SiteSettingRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** The editable texts of the website: everyone reads them, only an admin changes them. */
@Service
public class SiteContentService {

    private static final Logger log = LoggerFactory.getLogger(SiteContentService.class);
    private static final String NAME = "site";

    private final SiteSettingRepository settings;
    private final Admins admins;
    private final JsonMapper json;
    private final ActivityLog activity;
    private final Permissions permissions;

    SiteContentService(SiteSettingRepository settings, Admins admins, JsonMapper json, ActivityLog activity,
            Permissions permissions) {
        this.permissions = permissions;
        this.settings = settings;
        this.admins = admins;
        this.json = json;
        this.activity = activity;
    }

    public SiteContent.Settings switches() {
        SiteContent.Settings saved = get().settings();
        return saved == null ? new SiteContent.Settings(null, null, null) : saved;
    }

    @Transactional(readOnly = true)
    public SiteContent get() {
        return settings.findById(NAME).map(setting -> {
            try {
                return json.readValue(setting.getContent(), SiteContent.class);
            } catch (JacksonException e) {
                // a damaged row must not break the whole website: show the built-in texts
                log.warn("The saved site content could not be read: {}", e.getMessage());
                return SiteContent.EMPTY;
            }
        }).orElse(SiteContent.EMPTY);
    }

    private Map<String, Boolean> savedTable() {
        SiteContent.Settings now = get().settings();
        return now == null ? null : now.permissions();
    }

    /** The texts and switches. Who may do what is not changed here: that has its own method, savePermissions. */
    @Transactional
    public SiteContent save(SiteContent content, Long adminId) {
        admins.require(adminId, Permissions.Action.SITE);
        SiteContent clean = withPermissions(clean(content), savedTable());
        persist(clean);
        activity.record(adminId, "Edited site content", null);
        log.info("Admin {} changed the site content", adminId);
        return clean;
    }

    /** The Roles & Permissions table, for admins only: it must stay reachable whatever powers are switched off. */
    @Transactional
    public SiteContent savePermissions(Map<String, Boolean> table, Long adminId) {
        admins.require(adminId);
        SiteContent now = get();
        SiteContent.Settings settings = now.settings();
        SiteContent changed = new SiteContent(now.siteName(), now.hero(), now.faqs(), now.guide(),
                cleanSettings(new SiteContent.Settings(settings == null ? null : settings.registrationOpen(),
                        settings == null ? null : settings.uploadsOpen(), table)), now.categories());
        persist(changed);
        activity.record(adminId, "Changed the permissions", null);
        log.info("Admin {} changed the permissions", adminId);
        return changed;
    }

    /** The whole table as it counts now, built-in rules included, so the admin page shows what the server does. */
    public Map<String, Boolean> permissionTable(Long adminId) {
        admins.require(adminId);
        return permissions.effective();
    }

    /** Switches one cell. */
    @Transactional
    public Map<String, Boolean> setPermission(String key, boolean allowed, Long adminId) {
        admins.require(adminId);
        if (!Permissions.validKey(key)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown permission");
        }
        Map<String, Boolean> table = new java.util.HashMap<>(savedTable() == null ? Map.of() : savedTable());
        table.put(key, allowed);
        savePermissions(table, adminId);
        return permissions.effective();
    }

    private void persist(SiteContent content) {
        String text;
        try {
            text = json.writeValueAsString(content);
        } catch (JacksonException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The content could not be saved");
        }
        settings.findById(NAME).ifPresentOrElse(
                setting -> setting.setContent(text),
                () -> settings.save(new SiteSetting(NAME, text)));
        permissions.refresh();
    }

    /** Back to the built-in texts; the permission table stays. */
    @Transactional
    public void reset(Long adminId) {
        admins.require(adminId, Permissions.Action.SITE);
        persist(withPermissions(SiteContent.EMPTY, savedTable()));
        activity.record(adminId, "Reset site content", null);
        log.info("Admin {} reset the site content", adminId);
    }

    /** Texts without surrounding spaces; empty ones count as never edited. */
    private static SiteContent clean(SiteContent content) {
        Hero hero = content.hero() == null ? null : new Hero(
                blank(content.hero().title1()), blank(content.hero().title2()),
                blank(content.hero().tagline()), blank(content.hero().buttonText()));
        List<Faq> faqs = content.faqs() == null ? null : content.faqs().stream()
                .map(faq -> new Faq(faq.question().strip(), faq.answer().strip())).toList();
        List<GuideSection> guide = content.guide() == null ? null : content.guide().stream()
                .map(section -> new GuideSection(section.title().strip(),
                        section.steps() == null ? List.of() : section.steps().stream().map(String::strip).toList()))
                .toList();
        List<SiteContent.CategoryConfig> categories = content.categories() == null ? null : content.categories().stream()
                .map(c -> new SiteContent.CategoryConfig(c.value().strip(), blank(c.label()), c.hidden())).toList();
        return new SiteContent(blank(content.siteName()), hero, faqs, guide, cleanSettings(content.settings()), categories);
    }

    /** Only the known cells of the permission table are kept. */
    private static SiteContent.Settings cleanSettings(SiteContent.Settings settings) {
        if (settings == null) {
            return null;
        }
        Map<String, Boolean> table = settings.permissions() == null ? null : settings.permissions().entrySet().stream()
                .filter(entry -> Permissions.validKey(entry.getKey()) && entry.getValue() != null)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return new SiteContent.Settings(settings.registrationOpen(), settings.uploadsOpen(),
                table == null || table.isEmpty() ? null : table);
    }

    private static SiteContent withPermissions(SiteContent content, Map<String, Boolean> table) {
        SiteContent.Settings now = content.settings();
        SiteContent.Settings settings = new SiteContent.Settings(now == null ? null : now.registrationOpen(),
                now == null ? null : now.uploadsOpen(), table);
        return new SiteContent(content.siteName(), content.hero(), content.faqs(), content.guide(), settings,
                content.categories());
    }

    private static String blank(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
