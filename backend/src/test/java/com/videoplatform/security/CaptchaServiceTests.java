package com.videoplatform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.videoplatform.exception.ApiException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The picture code works once, only with the right digits, and is a real picture. */
class CaptchaServiceTests {

    private final CaptchaService captchas = new CaptchaService(true);

    @Test
    void aCodeWorksOnceAndOnlyWithTheRightDigits() {
        var challenge = captchas.issue();
        assertThat(challenge.code()).matches("\\d{5}");
        captchas.verify(challenge.id(), challenge.code());
        // used up: the same answer does not work a second time
        assertThatThrownBy(() -> captchas.verify(challenge.id(), challenge.code())).isInstanceOf(ApiException.class);

        var other = captchas.issue();
        String wrong = other.code().equals("00000") ? "11111" : "00000";
        assertThatThrownBy(() -> captchas.verify(other.id(), wrong)).isInstanceOf(ApiException.class);
        // a wrong try also uses the code up, so it cannot be guessed again and again
        assertThatThrownBy(() -> captchas.verify(other.id(), other.code())).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> captchas.verify(null, "12345")).isInstanceOf(ApiException.class);
    }

    @Test
    void thePictureIsAPngOfTheExpectedSizeAndDiffersEveryTime() throws IOException {
        byte[] first = captchas.render("12345");
        byte[] second = captchas.render("12345");
        var image = ImageIO.read(new ByteArrayInputStream(first));
        assertThat(image.getWidth()).isEqualTo(180);
        assertThat(image.getHeight()).isEqualTo(60);
        assertThat(first).isNotEqualTo(second);
        String dump = System.getProperty("captcha.dump");
        if (dump != null) {
            for (int i = 0; i < 8; i++) {
                Files.write(Path.of(dump, "captcha-" + i + ".png"), captchas.render("" + (i * 13579 % 100000 + 10000)));
            }
        }
    }
}
