package com.macao.gameservice.bots;

import java.time.Duration;
import java.time.Instant;
import org.springframework.scheduling.TaskScheduler;

public class DelayedBotTurnScheduler implements BotTurnScheduler {

    private final TaskScheduler scheduler;
    private final Duration delay;

    public DelayedBotTurnScheduler(TaskScheduler scheduler, Duration delay) {
        this.scheduler = scheduler;
        this.delay = delay;
    }

    @Override
    public void schedule(Runnable turn) {
        scheduler.schedule(turn, Instant.now().plus(delay));
    }
}
