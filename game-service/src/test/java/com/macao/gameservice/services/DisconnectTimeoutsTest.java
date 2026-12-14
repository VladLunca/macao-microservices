package com.macao.gameservice.services;

import static org.assertj.core.api.Assertions.assertThat;

import com.macao.engine.bot.RandomBot;
import com.macao.engine.card.RandomShuffler;
import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.domain.Player;
import com.macao.gameservice.registry.InMemoryGameRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

class DisconnectTimeoutsTest {

    private static final Duration GRACE = Duration.ofMillis(100);

    private final ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
    private final GameService gameService = new GameService(new InMemoryGameRegistry(),
            new RandomShuffler(new Random(1)), session -> { }, new RandomBot(new Random(2)), turn -> { }, ended -> { });
    private final DisconnectTimeouts timeouts;
    private final GameSession game;

    DisconnectTimeoutsTest() {
        scheduler.initialize();
        timeouts = new DisconnectTimeouts(gameService, scheduler, GRACE);
        game = gameService.create(List.of(
                new Player("1", "ana", false),
                new Player("2", "bob", false),
                new Player("bot-1", "Bot 1", true)));
    }

    @AfterEach
    void stopScheduler() {
        scheduler.shutdown();
    }

    @Test
    void aPlayerWhoDoesNotComeBackIsTakenOver() throws InterruptedException {
        timeouts.disconnected(game.gameId(), "1");

        assertThat(eventually(() -> game.isBotControlled("1"))).isTrue();
        assertThat(game.isBotControlled("2")).isFalse();
    }

    @Test
    void comingBackInTimeCancelsTheTimeout() throws InterruptedException {
        timeouts.disconnected(game.gameId(), "1");
        timeouts.connected(game.gameId(), "1");

        Thread.sleep(GRACE.multipliedBy(3));

        assertThat(game.isBotControlled("1")).isFalse();
    }

    @Test
    void comingBackLaterGivesTheSeatBack() throws InterruptedException {
        timeouts.disconnected(game.gameId(), "1");
        assertThat(eventually(() -> game.isBotControlled("1"))).isTrue();

        timeouts.connected(game.gameId(), "1");

        assertThat(game.isBotControlled("1")).isFalse();
    }

    @Test
    void humansWhoNeverConnectAreTakenOver() throws InterruptedException {
        timeouts.awaitPlayers(game);
        timeouts.connected(game.gameId(), "2");

        assertThat(eventually(() -> game.isBotControlled("1"))).isTrue();
        Thread.sleep(GRACE.multipliedBy(2));
        assertThat(game.isBotControlled("2")).isFalse();
        assertThat(game.isBotControlled("bot-1")).isTrue();
    }

    private static boolean eventually(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            if (condition.getAsBoolean()) {
                return true;
            }
            Thread.sleep(20);
        }
        return false;
    }
}
