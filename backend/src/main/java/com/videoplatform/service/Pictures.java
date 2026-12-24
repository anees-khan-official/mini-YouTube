package com.videoplatform.service;

import com.videoplatform.exception.ApiException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

/** Reads uploaded JPEG and PNG pictures: profile photos and thumbnails. */
final class Pictures {

    private static final int MAX_SIDE = 4096;

    private Pictures() {
    }

    static BufferedImage read(MultipartFile file, long maxBytes) {
        if (file.getSize() > maxBytes) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE,
                    "The picture is larger than " + maxBytes / (1024 * 1024) + " MB");
        }
        ApiException notAPicture = new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Choose a JPEG or PNG picture");
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(file.getBytes()))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw notAPicture;
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png")) {
                    throw notAPicture;
                }
                reader.setInput(in);
                // checked before decoding, so a tiny file cannot claim a huge picture
                if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
                    throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "The picture is too large");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw notAPicture; // damaged file
        }
    }

    /** The same picture, at most maxSide wide and high, on white behind transparent parts. */
    static BufferedImage fit(BufferedImage source, int maxSide) {
        double scale = Math.min(1, (double) maxSide / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(source, 0, 0, width, height, Color.WHITE, null);
        graphics.dispose();
        return result;
    }
}
