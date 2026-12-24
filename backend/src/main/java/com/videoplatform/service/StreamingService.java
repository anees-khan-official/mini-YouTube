package com.videoplatform.service;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.WritableByteChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.springframework.stereotype.Service;

@Service
public class StreamingService {

    private static final long BLOCK = 1024 * 1024;

    /** Copies part of a file to the client a block at a time, so memory use stays small. */
    public void write(Path file, ByteRange range, OutputStream out) throws IOException {
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
            WritableByteChannel target = Channels.newChannel(out);
            long position = range.start();
            long remaining = range.length();
            while (remaining > 0) {
                long sent = channel.transferTo(position, Math.min(remaining, BLOCK), target);
                if (sent <= 0) {
                    throw new IOException("File ended early: " + file.getFileName());
                }
                position += sent;
                remaining -= sent;
            }
        }
    }
}
