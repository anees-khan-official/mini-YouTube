package com.videoplatform.security;

import com.videoplatform.exception.ApiException;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Picture codes that stop simple scripts from registering or guessing passwords. The digits are
 * drawn as lines, so no fonts need to be installed. Codes are kept in memory, work once and
 * expire. This slows bots down; the rate limits are the real protection.
 */
@Service
public class CaptchaService {

    /** A code waiting to be typed back. */
    public record Challenge(String id, String code) {
    }

    private record Entry(String code, Instant expires) {
    }

    private static final Duration LIFETIME = Duration.ofMinutes(5);
    private static final int MAX_PENDING = 10_000;
    private static final int LENGTH = 5;
    private static final int WIDTH = 180;
    private static final int HEIGHT = 60;

    /** Each digit as strokes of x,y points on a 4 by 6 grid. */
    private static final int[][][] DIGITS = {
            {{1, 0, 3, 0, 4, 1, 4, 5, 3, 6, 1, 6, 0, 5, 0, 1, 1, 0}},
            {{1, 1, 2, 0, 2, 6}, {1, 6, 3, 6}},
            {{0, 1, 1, 0, 3, 0, 4, 1, 4, 2, 0, 6, 4, 6}},
            {{0, 0, 4, 0, 2, 2, 4, 4, 4, 5, 3, 6, 1, 6, 0, 5}},
            {{3, 6, 3, 0, 0, 4, 4, 4}},
            {{4, 0, 0, 0, 0, 3, 3, 3, 4, 4, 4, 5, 3, 6, 0, 6}},
            {{3, 0, 1, 1, 0, 3, 0, 5, 1, 6, 3, 6, 4, 5, 4, 4, 3, 3, 0, 3}},
            {{0, 0, 4, 0, 1, 6}},
            {{1, 0, 3, 0, 4, 1, 4, 2, 3, 3, 1, 3, 0, 2, 0, 1, 1, 0}, {1, 3, 0, 4, 0, 5, 1, 6, 3, 6, 4, 5, 4, 4, 3, 3}},
            {{4, 3, 1, 3, 0, 2, 0, 1, 1, 0, 3, 0, 4, 1, 4, 3, 3, 5, 1, 6}},
    };

    private final Map<String, Entry> pending = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final boolean enabled;

    CaptchaService(@Value("${app.captcha.enabled}") boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Challenge issue() {
        if (pending.size() >= MAX_PENDING) {
            removeExpired();
            if (pending.size() >= MAX_PENDING) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Busy, try again in a few minutes");
            }
        }
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < LENGTH; i++) {
            code.append(random.nextInt(10));
        }
        String id = UUID.randomUUID().toString();
        pending.put(id, new Entry(code.toString(), Instant.now().plus(LIFETIME)));
        return new Challenge(id, code.toString());
    }

    /** Checks an answer. The code is used up either way, so it cannot be guessed repeatedly. */
    public void verify(String id, String answer) {
        if (!enabled) {
            return;
        }
        Entry entry = id == null ? null : pending.remove(id);
        if (entry == null || answer == null || entry.expires().isBefore(Instant.now())
                || !entry.code().equals(answer.replace(" ", ""))) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "The code from the picture is wrong or has expired");
        }
    }

    private void removeExpired() {
        Instant now = Instant.now();
        pending.values().removeIf(entry -> entry.expires().isBefore(now));
    }

    /** The code as a PNG picture with some noise. */
    public byte[] render(String code) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(238, 240, 247));
            g.fillRect(0, 0, WIDTH, HEIGHT);
            for (int i = 0; i < 250; i++) {
                g.setColor(randomColor(90, 200));
                g.fillRect(random.nextInt(WIDTH), random.nextInt(HEIGHT), 2, 2);
            }
            AffineTransform straight = g.getTransform();
            for (int i = 0; i < code.length(); i++) {
                g.translate(14 + i * 33 + random.nextInt(5), 11 + random.nextInt(9));
                g.rotate((random.nextDouble() - 0.5) * 0.5, 11, 17);
                g.shear((random.nextDouble() - 0.5) * 0.3, 0);
                g.setStroke(new BasicStroke(2.6f + random.nextFloat(), BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND));
                g.setColor(randomColor(20, 110));
                g.draw(shape(code.charAt(i) - '0'));
                g.setTransform(straight);
            }
            g.setStroke(new BasicStroke(1.3f));
            for (int i = 0; i < 4; i++) {
                g.setColor(randomColor(60, 160));
                g.drawLine(random.nextInt(WIDTH / 3), random.nextInt(HEIGHT),
                        WIDTH - random.nextInt(WIDTH / 3), random.nextInt(HEIGHT));
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path2D shape(int digit) {
        Path2D path = new Path2D.Double();
        for (int[] stroke : DIGITS[digit]) {
            for (int i = 0; i < stroke.length; i += 2) {
                double x = stroke[i] * 5.5 + random.nextDouble() * 2 - 1;
                double y = stroke[i + 1] * 5.7 + random.nextDouble() * 2 - 1;
                if (i == 0) {
                    path.moveTo(x, y);
                } else {
                    path.lineTo(x, y);
                }
            }
        }
        return path;
    }

    private Color randomColor(int from, int to) {
        return new Color(from + random.nextInt(to - from), from + random.nextInt(to - from),
                from + random.nextInt(to - from));
    }
}
