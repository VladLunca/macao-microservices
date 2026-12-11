package com.macao.gameservice.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.RandomShuffler;
import com.macao.engine.card.ReplayShuffler;
import com.macao.engine.game.Game;
import com.macao.engine.game.IllegalMoveException;
import com.macao.engine.move.Move;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class GameSessionTest {

    private static final List<Player> PLAYERS = List.of(
            new Player("1", "ana", false),
            new Player("2", "bob", false),
            new Player("bot-1", "Bot 1", true));

    private final GameSession session = GameSession.start("g1", PLAYERS, new RandomShuffler(new Random(7)));

    @Test
    void startsWithTheGivenPlayersAndRecordsTheFirstShuffle() {
        assertThat(session.gameId()).isEqualTo("g1");
        assertThat(session.players()).isEqualTo(PLAYERS);
        assertThat(session.currentPlayer()).isEqualTo("1");
        assertThat(session.shuffles()).hasSize(1);
        assertThat(session.turns()).isEmpty();
    }

    @Test
    void aLegalMoveIsLogged() {
        Move move = session.legalMoves("1").getFirst();

        session.apply("1", move);

        assertThat(session.turns()).containsExactly(new GameSession.Turn("1", move));
        assertThat(session.currentPlayer()).isNotEqualTo("1");
    }

    @Test
    void anIllegalMoveIsNotLogged() {
        assertThatThrownBy(() -> session.apply("2", new Move.Draw()))
                .isInstanceOf(IllegalMoveException.class);

        assertThat(session.turns()).isEmpty();
    }

    @Test
    void theLogRebuildsTheSameGame() {
        for (int i = 0; i < 60 && !session.isFinished(); i++) {
            String player = session.currentPlayer();
            session.apply(player, session.legalMoves(player).getFirst());
        }

        Game replayed = Game.start(List.of("1", "2", "bot-1"), new ReplayShuffler(session.shuffles()));
        session.turns().forEach(turn -> replayed.apply(turn.playerId(), turn.move()));

        for (Player player : PLAYERS) {
            assertThat(replayed.viewFor(player.playerId())).isEqualTo(session.viewFor(player.playerId()));
        }
    }

    @Test
    void theLogCannotBeChangedFromOutside() {
        session.apply("1", session.legalMoves("1").getFirst());

        assertThatThrownBy(() -> session.turns().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> session.shuffles().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void onlyRealBotsStartBotControlled() {
        assertThat(session.isBotControlled("bot-1")).isTrue();
        assertThat(session.isBotControlled("1")).isFalse();
    }

    @Test
    void aHumanSeatCanBeTakenOverAndGivenBack() {
        session.takeOver("1");
        assertThat(session.isBotControlled("1")).isTrue();

        session.giveBack("1");
        assertThat(session.isBotControlled("1")).isFalse();
    }

    @Test
    void aRealBotIsNeverGivenBack() {
        session.giveBack("bot-1");

        assertThat(session.isBotControlled("bot-1")).isTrue();
    }

    @Test
    void onlyPlayersOfTheGameCanBeTakenOver() {
        assertThatThrownBy(() -> session.takeOver("stranger")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void turnCountFollowsTheMoves() {
        session.apply("1", new Move.Draw());

        assertThat(session.turnCount()).isEqualTo(1);
    }
}
