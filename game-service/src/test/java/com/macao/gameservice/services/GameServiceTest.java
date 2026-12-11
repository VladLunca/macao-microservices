package com.macao.gameservice.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.RandomShuffler;
import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.domain.Player;
import com.macao.gameservice.exceptions.NotFoundException;
import com.macao.gameservice.registry.InMemoryGameRegistry;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class GameServiceTest {

    private static final Player ANA = new Player("1", "ana", false);
    private static final Player BOT = new Player("bot-1", "Bot 1", true);

    private final InMemoryGameRegistry registry = new InMemoryGameRegistry();
    private final GameService service = new GameService(registry, new RandomShuffler(new Random(1)));

    @Test
    void createStartsAndSavesTheGame() {
        GameSession session = service.create(List.of(ANA, BOT));

        assertThat(session.gameId()).isNotBlank();
        assertThat(session.players()).containsExactly(ANA, BOT);
        assertThat(registry.findById(session.gameId())).containsSame(session);
    }

    @Test
    void everyGameGetsItsOwnId() {
        assertThat(service.create(List.of(ANA, BOT)).gameId())
                .isNotEqualTo(service.create(List.of(ANA, BOT)).gameId());
    }

    @Test
    void getReturnsTheLiveSession() {
        GameSession session = service.create(List.of(ANA, BOT));

        assertThat(service.get(session.gameId())).isSameAs(session);
    }

    @Test
    void getFailsForAnUnknownGame() {
        assertThatThrownBy(() -> service.get("missing"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Game missing not found");
    }

    @Test
    void anInvalidListOfPlayersIsRejected() {
        assertThatThrownBy(() -> service.create(List.of(ANA)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(List.of(ANA, ANA)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
