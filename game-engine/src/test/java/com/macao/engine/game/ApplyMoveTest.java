package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.move.Move;
import java.util.List;
import org.junit.jupiter.api.Test;

class ApplyMoveTest {

    @Test
    void appliesAPlay() {
        Game game = game(c(NINE, HEARTS), List.of(c(KING, HEARTS), c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        game.apply("alice", Move.Play.of(c(KING, HEARTS)));

        assertThat(game.topCard()).isEqualTo(c(KING, HEARTS));
        assertThat(game.hand("alice")).containsExactly(c(FIVE, SPADES));
        assertThat(game.currentPlayer()).isEqualTo("bob");
    }

    @Test
    void appliesAChainWithAChosenSuit() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(SEVEN, HEARTS), c(ACE, HEARTS), c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        game.apply("alice", new Move.Play(List.of(c(SEVEN, HEARTS), c(ACE, HEARTS)), SPADES));

        assertThat(game.topCard()).isEqualTo(c(ACE, HEARTS));
        assertThat(game.activeSuit()).contains(SPADES);
        assertThat(game.hand("alice")).containsExactly(c(FIVE, SPADES));
    }

    @Test
    void appliesADraw() {
        Game game = game(c(NINE, HEARTS), FILLER, FILLER, FILLER, DRAW_PILE);

        game.apply("alice", new Move.Draw());

        assertThat(game.hand("alice")).hasSize(FILLER.size() + 1);
        assertThat(game.currentPlayer()).isEqualTo("bob");
    }

    @Test
    void keepsTheSameRulesAsTheDirectCalls() {
        Game game = game(c(NINE, HEARTS), List.of(c(KING, SPADES), c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.apply("alice", Move.Play.of(c(KING, SPADES))))
                .isInstanceOf(IllegalMoveException.class);
        assertThatThrownBy(() -> game.apply("bob", new Move.Draw()))
                .isInstanceOf(IllegalMoveException.class);
        assertThat(game.currentPlayer()).isEqualTo("alice");
    }

    @Test
    void aPlayCannotBeEmpty() {
        assertThatThrownBy(() -> new Move.Play(List.of(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
