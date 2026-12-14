package com.macao.gameservice.services;

import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.events.GameEnded;
import com.macao.gameservice.events.GameEventPublisher;
import com.macao.gameservice.registry.GameRegistry;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

@Component
public class FinishedGames implements GameEndHandler {

    private final GameEventPublisher publisher;
    private final GameRegistry registry;
    private final TaskScheduler scheduler;
    private final Duration retention;

    public FinishedGames(GameEventPublisher publisher, GameRegistry registry,
                         @Qualifier("botTaskScheduler") TaskScheduler scheduler,
                         @Value("${game.finished-retention:5m}") Duration retention) {
        this.publisher = publisher;
        this.registry = registry;
        this.scheduler = scheduler;
        this.retention = retention;
    }

    @Override
    public void gameEnded(GameSession session) {
        Instant now = Instant.now();
        scheduler.schedule(() -> registry.remove(session.gameId()), now.plus(retention));
        publisher.gameEnded(GameEnded.from(session, now));
    }
}
