package com.videoplatform.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** Background queues for FFmpeg work, so uploads are not kept waiting. */
@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean
    ThreadPoolTaskExecutor thumbnailExecutor() {
        return executor(1, "thumbnail-");
    }

    /** One conversion at a time: FFmpeg already uses all processor cores. */
    @Bean
    ThreadPoolTaskExecutor processingExecutor() {
        return executor(1, "processing-");
    }

    private static ThreadPoolTaskExecutor executor(int threads, String prefix) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(threads);
        executor.setThreadNamePrefix(prefix);
        return executor;
    }
}
