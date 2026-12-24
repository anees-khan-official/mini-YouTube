package com.videoplatform.service;

import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Sends email through the SMTP server from the MAIL_* settings, when there is one. */
@Component
public class Mailer {

    private static final Logger log = LoggerFactory.getLogger(Mailer.class);

    private final JavaMailSenderImpl sender; // null when email is not set up
    private final String from;

    Mailer(@Value("${app.mail.host}") String host, @Value("${app.mail.port}") int port,
            @Value("${app.mail.username}") String username, @Value("${app.mail.password}") String password,
            @Value("${app.mail.from}") String from) {
        this.from = from.isBlank() ? username : from;
        if (host.isBlank()) {
            sender = null;
            return;
        }
        sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        sender.setDefaultEncoding("UTF-8");
        boolean signIn = !username.isBlank();
        if (signIn) {
            sender.setUsername(username);
            sender.setPassword(password);
        }
        Properties settings = sender.getJavaMailProperties();
        settings.put("mail.smtp.auth", String.valueOf(signIn));
        if (port == 465) {
            settings.put("mail.smtp.ssl.enable", "true");
        } else {
            settings.put("mail.smtp.starttls.enable", "true");
            // a password is never sent unencrypted
            settings.put("mail.smtp.starttls.required", String.valueOf(signIn));
        }
        settings.put("mail.smtp.ssl.checkserveridentity", "true");
        settings.put("mail.smtp.connectiontimeout", "10000");
        settings.put("mail.smtp.timeout", "10000");
        settings.put("mail.smtp.writetimeout", "10000");
    }

    public boolean isConfigured() {
        return sender != null;
    }

    @Async("mailExecutor")
    public void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            sender.send(message);
        } catch (MailException e) {
            log.error("Could not send an email; check the MAIL_* settings: {}", e.getMessage());
        }
    }
}
