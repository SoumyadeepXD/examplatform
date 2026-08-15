package com.clgexam.server.config;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Value("${judge.max-concurrent-executions:4}")
    private int maxConcurrentExecutions;

    @Value("${judge.queue-capacity:50}")
    private int queueCapacity;

    @Bean(name = "judgeExecutor")
    public Executor judgeExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(maxConcurrentExecutions);
        executor.setMaxPoolSize(maxConcurrentExecutions);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("JudgeWorker-");
        // Reject execution if queue is full
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }
}
