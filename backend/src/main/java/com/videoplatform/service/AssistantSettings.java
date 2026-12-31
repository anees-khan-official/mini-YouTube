package com.videoplatform.service;

import com.videoplatform.dto.AdminRequests.Answer;
import com.videoplatform.dto.AdminRequests.AssistantConfig;
import com.videoplatform.entity.SiteSetting;
import com.videoplatform.repository.SiteSettingRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** What an admin decides about the assistant: on or off, and extra instructions for it. */
@Service
public class AssistantSettings {

    private static final Logger log = LoggerFactory.getLogger(AssistantSettings.class);
    private static final String NAME = "assistant";
    private static final AssistantConfig DEFAULT = new AssistantConfig(true, "", List.of());

    private final SiteSettingRepository settings;
    private final Admins admins;
    private final ActivityLog activity;
    private final JsonMapper json;

    AssistantSettings(SiteSettingRepository settings, Admins admins, ActivityLog activity, JsonMapper json) {
        this.settings = settings;
        this.admins = admins;
        this.activity = activity;
        this.json = json;
    }

    /** For an admin's page: the extra instructions are not for everyone. */
    public AssistantConfig getForAdmin(Long adminId) {
        admins.require(adminId, Permissions.Action.SITE);
        return get();
    }

    @Transactional(readOnly = true)
    public AssistantConfig get() {
        return settings.findById(NAME).map(setting -> {
            try {
                return json.readValue(setting.getContent(), AssistantConfig.class);
            } catch (JacksonException e) {
                log.warn("The saved assistant settings could not be read: {}", e.getMessage());
                return DEFAULT;
            }
        }).orElse(DEFAULT);
    }

    @Transactional
    public AssistantConfig save(AssistantConfig config, Long adminId) {
        admins.require(adminId, Permissions.Action.SITE);
        List<Answer> answers = config.answersOrEmpty().stream()
                .map(answer -> new Answer(answer.question().strip(), answer.answer().strip())).toList();
        AssistantConfig clean = new AssistantConfig(config.enabled(),
                config.instructions() == null ? "" : config.instructions().strip(), answers);
        String text = json.writeValueAsString(clean);
        settings.findById(NAME).ifPresentOrElse(setting -> setting.setContent(text),
                () -> settings.save(new SiteSetting(NAME, text)));
        activity.record(adminId, "Changed the assistant settings", clean.enabled() ? "On" : "Off");
        return clean;
    }
}
