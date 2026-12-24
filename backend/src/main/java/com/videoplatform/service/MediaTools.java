package com.videoplatform.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Runs FFmpeg and FFprobe. Arguments are passed as a list, never through a shell. */
@Component
public class MediaTools {

    private final String ffmpeg;
    private final String ffprobe;

    MediaTools(@Value("${app.ffmpeg.path}") String ffmpeg,
            @Value("${app.ffmpeg.probe-path}") String ffprobe) {
        this.ffmpeg = ffmpeg;
        this.ffprobe = ffprobe;
    }

    public String ffmpeg(Duration timeout, List<String> arguments) throws IOException, InterruptedException {
        return run(ffmpeg, List.of("-y", "-nostdin", "-v", "error"), arguments, timeout);
    }

    public String ffprobe(List<String> arguments) throws IOException, InterruptedException {
        return run(ffprobe, List.of("-v", "error"), arguments, Duration.ofMinutes(1));
    }

    private String run(String program, List<String> options, List<String> arguments, Duration timeout)
            throws IOException, InterruptedException {
        List<String> command = new ArrayList<>();
        command.add(program);
        command.addAll(options);
        command.addAll(arguments);

        Path output = Files.createTempFile("media", ".out");
        Path errors = Files.createTempFile("media", ".err");
        Process process = null;
        try {
            try {
                process = new ProcessBuilder(command)
                        .redirectOutput(output.toFile())
                        .redirectError(errors.toFile())
                        .start();
            } catch (IOException e) {
                throw new MediaException("The video processor is not available", true, e.getMessage());
            }
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new MediaException("Processing took too long", false, "timed out after " + timeout);
            }
            if (process.exitValue() != 0) {
                String log = Files.readString(errors).strip();
                throw new MediaException("The video could not be converted", true,
                        "exit " + process.exitValue() + ": " + log.substring(Math.max(0, log.length() - 1000)));
            }
            return Files.readString(output);
        } finally {
            // also reached on timeout and when the server is shutting down
            if (process != null && process.isAlive()) {
                process.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
            }
            Files.deleteIfExists(output);
            Files.deleteIfExists(errors);
        }
    }
}
