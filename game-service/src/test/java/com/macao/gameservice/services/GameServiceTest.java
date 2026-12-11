package com.macao.gameservice.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.RandomShuffler;
import com.macao.engine.game.IllegalMoveException;
import com.macao.engine.move.Move;
import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.domain.Player;
import com.macao.gameservice.exceptions.NotFoundException;
import com.macao.gameservice.exceptions.NotInGameException;
import com.macao.gameservice.registry.InMemoryGameRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class GameServiceTest {

    private static final Player ANA = new Player("1", "ana", false);
    private static final Player BOT = new Player("bot-1", "Bot 1", true);

    private final InMemoryGameRegistry registry = new InMemoryGameRegistry();
    private final List<GameSession> notified = new ArrayList<>();
    private final GameService service = new GameService(registry, new RandomShuffler(new Random(1)), notified::add);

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

    @Test
    void aLegalMoveIsAppliedAndAnnounced() {
        GameSession session = service.create(List.of(ANA, BOT));
        Move move = session.legalMoves("1").getFirst();

        service.move(session.gameId(), "1", move);

        assertThat(session.turns()).containsExactly(new GameSession.Turn("1", move));
        assertThat(notified).containsExactly(session);
    }

    @Test
    void anIllegalMoveIsNotAnnounced() {
        GameSession session = service.create(List.of(ANA, BOT));

        assertThatThrownBy(() -> service.move(session.gameId(), "bot-1", new Move.Draw()))
                .isInstanceOf(IllegalMoveException.class);
        assertThat(notified).isEmpty();
    }

    @Test
    void onlyPlayersOfTheGameCanMove() {
        GameSession session = service.create(List.of(ANA, BOT));

        assertThatThrownBy(() -> service.move(session.gameId(), "stranger", new Move.Draw()))
                .isInstanceOf(NotInGameException.class);
        assertThat(session.turns()).isEmpty();
    }

    @Test
    void movingInAnUnknownGameFails() {
        assertThatThrownBy(() -> service.move("missing", "1", new Move.Draw()))
                .isInstanceOf(NotFoundException.class);
    }
}
