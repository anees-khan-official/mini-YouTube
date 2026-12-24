package com.videoplatform.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** Sends to a stand-in mail server on this computer; nothing leaves it. */
class MailerTests {

    @Test
    void sendsThroughTheConfiguredServer() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            CompletableFuture<String> received = CompletableFuture.supplyAsync(() -> accept(server));
            Mailer mailer = new Mailer("127.0.0.1", server.getLocalPort(), "", "", "site@example.invalid");
            assertThat(mailer.isConfigured()).isTrue();

            mailer.send("person@example.invalid", "Your code", "The code is 123456");

            assertThat(received.get(10, TimeUnit.SECONDS))
                    .contains("RCPT TO:<person@example.invalid>")
                    .contains("Subject: Your code")
                    .contains("The code is 123456");
        }
    }

    @Test
    void withoutAHostNothingIsSetUp() {
        assertThat(new Mailer("", 587, "", "", "").isConfigured()).isFalse();
    }

    /** Just enough of SMTP to take one message. */
    private static String accept(ServerSocket server) {
        StringBuilder all = new StringBuilder();
        try (Socket socket = server.accept();
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {
            out.print("220 test\r\n");
            out.flush();
            boolean data = false;
            String line;
            while ((line = in.readLine()) != null) {
                all.append(line).append('\n');
                String reply = null;
                if (data) {
                    if (line.equals(".")) {
                        data = false;
                        reply = "250 ok";
                    }
                } else if (line.startsWith("DATA")) {
                    data = true;
                    reply = "354 go on";
                } else if (line.startsWith("QUIT")) {
                    reply = "221 bye";
                } else {
                    reply = "250 ok";
                }
                if (reply != null) {
                    out.print(reply + "\r\n");
                    out.flush();
                }
                if (line.startsWith("QUIT")) {
                    break;
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return all.toString();
    }
}
