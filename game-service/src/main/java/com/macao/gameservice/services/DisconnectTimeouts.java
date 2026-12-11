package com.macao.gameservice.services;

import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.domain.Player;
import com.macao.gameservice.exceptions.NotFoundException;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

@Component
public class DisconnectTimeouts {

    private final GameService gameService;
    private final TaskScheduler scheduler;
    private final Duration grace;
    private final Map<String, ScheduledFuture<?>> pending = new HashMap<>();

    public DisconnectTimeouts(GameService gameService,
                              @Qualifier("botTaskScheduler") TaskScheduler scheduler,
                              @Value("${game.reconnect-grace:60s}") Duration grace) {
        this.gameService = gameService;
        this.scheduler = scheduler;
        this.grace = grace;
    }

    public void awaitPlayers(GameSession session) {
        session.players().stream()
                .filter(player -> !player.bot())
                .map(Player::playerId)
                .forEach(playerId -> disconnected(session.gameId(), playerId));
    }

    public synchronized void disconnected(String gameId, String playerId) {
        ScheduledFuture<?> timeout = scheduler.schedule(() -> expire(gameId, playerId), Instant.now().plus(grace));
        ScheduledFuture<?> previous = pending.put(key(gameId, playerId), timeout);
        if (previous != null) {
            previous.cancel(false);
        }
    }

    public synchronized void connected(String gameId, String playerId) {
        ScheduledFuture<?> timeout = pending.remove(key(gameId, playerId));
        if (timeout != null) {
            timeout.cancel(false);
        }
        gameService.giveBack(gameId, playerId);
    }

    private synchronized void expire(String gameId, String playerId) {
        if (pending.remove(key(gameId, playerId)) == null) {
            return;
        }
        try {
            gameService.takeOver(gameId, playerId);
        } catch (NotFoundException e) {
            // the game is already gone
        }
    }

    private static String key(String gameId, String playerId) {
        return gameId + ":" + playerId;
    }
}
