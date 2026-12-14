package com.macao.gameservice.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.bot.RandomBot;
import com.macao.engine.card.RandomShuffler;
import com.macao.engine.game.IllegalMoveException;
import com.macao.engine.move.Move;
import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.domain.Player;
import com.macao.gameservice.exceptions.NotFoundException;
import com.macao.gameservice.exceptions.NotInGameException;
import com.macao.gameservice.registry.InMemoryGameRegistry;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class GameServiceTest {

    private static final Player ANA = new Player("1", "ana", false);
    private static final Player BOB = new Player("2", "bob", false);
    private static final Player BOT = new Player("bot-1", "Bot 1", true);
    private static final Player OTHER_BOT = new Player("bot-2", "Bot 2", true);

    private final InMemoryGameRegistry registry = new InMemoryGameRegistry();
    private final List<GameSession> notified = new ArrayList<>();
    private final Deque<Runnable> botTurns = new ArrayDeque<>();
    private final List<GameSession> ended = new ArrayList<>();
    private final GameService service = new GameService(registry, new RandomShuffler(new Random(1)),
            notified::add, new RandomBot(new Random(2)), botTurns::add, ended::add);

    @Test
    void createStartsSavesAndAnnouncesTheGame() {
        GameSession session = service.create(List.of(ANA, BOT));

        assertThat(session.gameId()).isNotBlank();
        assertThat(session.players()).containsExactly(ANA, BOT);
        assertThat(registry.findById(session.gameId())).containsSame(session);
        assertThat(notified).containsExactly(session);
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
        GameSession session = service.create(List.of(ANA, BOB));
        notified.clear();
        Move move = session.legalMoves("1").getFirst();

        service.move(session.gameId(), "1", move);

        assertThat(session.turns()).containsExactly(new GameSession.Turn("1", move));
        assertThat(notified).containsExactly(session);
    }

    @Test
    void anIllegalMoveIsNotAnnounced() {
        GameSession session = service.create(List.of(ANA, BOB));
        notified.clear();

        assertThatThrownBy(() -> service.move(session.gameId(), "2", new Move.Draw()))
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

    @Test
    void theBotPlaysAfterTheHuman() {
        GameSession session = service.create(List.of(ANA, BOT));
        assertThat(botTurns).isEmpty();

        service.move(session.gameId(), "1", new Move.Draw());
        assertThat(botTurns).hasSize(1);
        runBotTurns();

        assertThat(session.turns()).extracting(GameSession.Turn::playerId).containsExactly("1", "bot-1");
        assertThat(session.currentPlayer()).isEqualTo("1");
    }

    @Test
    void aGameThatStartsWithABotGetsGoingByItself() {
        GameSession session = service.create(List.of(BOT, ANA));

        runBotTurns();

        assertThat(session.turns()).extracting(GameSession.Turn::playerId).containsExactly("bot-1");
    }

    @Test
    void aGameOfBotsPlaysToTheEnd() {
        GameSession session = service.create(List.of(BOT, OTHER_BOT));

        runBotTurns();

        assertThat(session.isFinished()).isTrue();
        assertThat(session.winner()).isPresent();
        assertThat(ended).containsExactly(session);
    }

    @Test
    void leavingAFinishedGameDoesNotEndItAgain() {
        GameSession session = service.create(List.of(ANA, BOB));
        service.takeOver(session.gameId(), "1");
        service.takeOver(session.gameId(), "2");
        runBotTurns();
        assertThat(ended).containsExactly(session);

        service.takeOver(session.gameId(), "1");

        assertThat(ended).containsExactly(session);
    }

    @Test
    void aStaleBotTurnDoesNothing() {
        GameSession session = service.create(List.of(ANA, BOT));
        service.move(session.gameId(), "1", new Move.Draw());
        Runnable turn = botTurns.poll();

        turn.run();
        turn.run();

        assertThat(session.turns()).hasSize(2);
    }

    @Test
    void aBotTakesOverAHumanSeat() {
        GameSession session = service.create(List.of(ANA, BOB));

        service.takeOver(session.gameId(), "1");
        botTurns.poll().run();

        assertThat(session.turns()).extracting(GameSession.Turn::playerId).containsExactly("1");
        assertThat(session.currentPlayer()).isNotEqualTo("1");
    }

    @Test
    void aSeatGivenBackIsNoLongerPlayedByTheBot() {
        GameSession session = service.create(List.of(ANA, BOB));
        service.takeOver(session.gameId(), "1");

        notified.clear();

        service.giveBack(session.gameId(), "1");
        runBotTurns();

        assertThat(session.turns()).isEmpty();
        assertThat(notified).containsExactly(session);
    }

    private void runBotTurns() {
        for (int i = 0; i < 10_000 && !botTurns.isEmpty(); i++) {
            botTurns.poll().run();
        }
    }
}
