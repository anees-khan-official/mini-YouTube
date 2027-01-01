package com.videoplatform.security;

import com.videoplatform.exception.ApiException;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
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

    /**
     * The code as a PNG picture. Every digit has its own size, tilt and thickness; curved lines in
     * the colours of the digits run through them; and the whole picture is waved, so that the
     * digits do not keep the fixed shapes a program could look for.
     */
    public byte[] render(String code) {
        BufferedImage flat = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = flat.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, randomColor(215, 250), WIDTH, HEIGHT, randomColor(215, 250)));
            g.fillRect(0, 0, WIDTH, HEIGHT);
            // soft patches of colour, so that the background is not one flat colour to subtract
            for (int i = 0; i < 5; i++) {
                g.setColor(new Color(100 + random.nextInt(120), 100 + random.nextInt(120), 100 + random.nextInt(120), 35));
                int size = 18 + random.nextInt(34);
                g.fillOval(random.nextInt(WIDTH) - size / 2, random.nextInt(HEIGHT) - size / 2, size, size);
            }
            for (int i = 0; i < 230; i++) {
                g.setColor(randomColor(120, 215));
                g.fillRect(random.nextInt(WIDTH), random.nextInt(HEIGHT), 2, 2);
            }
            AffineTransform straight = g.getTransform();
            for (int i = 0; i < code.length(); i++) {
                g.translate(12 + i * 31 + random.nextInt(7) - 3, 9 + random.nextInt(12));
                double scale = 0.95 + random.nextDouble() * 0.2;
                g.rotate((random.nextDouble() - 0.5) * 0.5, 11, 17);
                g.scale(scale, scale);
                g.shear((random.nextDouble() - 0.5) * 0.3, 0);
                g.setStroke(new BasicStroke(3.0f + random.nextFloat() * 0.8f, BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND));
                g.setColor(randomColor(10, 85));
                g.draw(shape(code.charAt(i) - '0'));
                g.setTransform(straight);
            }
            // curved lines over the digits, in the same dark colours
            for (int i = 0; i < 3; i++) {
                g.setStroke(new BasicStroke(1.3f + random.nextFloat() * 0.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(randomColor(70, 160));
                Path2D curve = new Path2D.Double();
                curve.moveTo(random.nextInt(WIDTH / 4), random.nextInt(HEIGHT));
                curve.curveTo(WIDTH * 0.3, random.nextInt(HEIGHT), WIDTH * 0.65, random.nextInt(HEIGHT),
                        WIDTH - random.nextInt(WIDTH / 4), random.nextInt(HEIGHT));
                g.draw(curve);
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(wave(flat), "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Moves every point a little, following two slow waves in different directions. */
    private BufferedImage wave(BufferedImage source) {
        BufferedImage waved = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        double sideways = 1.4 + random.nextDouble() * 1.2;
        double upDown = 1.2 + random.nextDouble() * 1.0;
        double lengthX = 28 + random.nextDouble() * 20;
        double lengthY = 55 + random.nextDouble() * 25;
        double startX = random.nextDouble() * Math.PI * 2;
        double startY = random.nextDouble() * Math.PI * 2;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int fromX = (int) Math.round(x + sideways * Math.sin(2 * Math.PI * y / lengthX + startX));
                int fromY = (int) Math.round(y + upDown * Math.sin(2 * Math.PI * x / lengthY + startY));
                fromX = Math.max(0, Math.min(WIDTH - 1, fromX));
                fromY = Math.max(0, Math.min(HEIGHT - 1, fromY));
                waved.setRGB(x, y, source.getRGB(fromX, fromY));
            }
        }
        return waved;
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
