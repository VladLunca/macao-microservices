package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.Card;

import java.util.List;

import org.junit.jupiter.api.Test;

class AttackTest {

    @Test
    void twoMakesNextPlayerDrawTwo() {
        Game game = game(c(NINE, HEARTS), List.of(c(TWO, HEARTS), c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", c(TWO, HEARTS));
        assertThat(game.pendingDraw()).isEqualTo(2);

        assertThat(game.draw("bob")).hasSize(2);
        assertThat(game.pendingDraw()).isZero();
        assertThat(game.currentPlayer()).isEqualTo("carol");
    }

    @Test
    void attacksStack() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(TWO, HEARTS), c(FIVE, SPADES)),
                List.of(c(THREE, HEARTS), c(SIX, SPADES)),
                FILLER, DRAW_PILE);

        game.play("alice", c(TWO, HEARTS));
        game.play("bob", c(THREE, HEARTS));

        assertThat(game.pendingDraw()).isEqualTo(5);
        assertThat(game.draw("carol")).hasSize(5);
    }

    @Test
    void attackCanBeAnsweredBySameRankOfAnotherSuit() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(TWO, HEARTS), c(FIVE, SPADES)),
                List.of(c(TWO, SPADES), c(SIX, SPADES)),
                FILLER, DRAW_PILE);

        game.play("alice", c(TWO, HEARTS));
        game.play("bob", c(TWO, SPADES));

        assertThat(game.pendingDraw()).isEqualTo(4);
    }

    @Test
    void underAttackOnlyTwoOrThreeCanBePlayed() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(TWO, HEARTS), c(FIVE, SPADES)),
                List.of(c(KING, HEARTS), c(FOUR, HEARTS), c(THREE, SPADES)),
                FILLER, DRAW_PILE);

        game.play("alice", c(TWO, HEARTS));

        assertThatThrownBy(() -> game.play("bob", c(KING, HEARTS))).isInstanceOf(IllegalMoveException.class);
        assertThatThrownBy(() -> game.play("bob", c(FOUR, HEARTS))).isInstanceOf(IllegalMoveException.class);
        // A 3 of another suit matches neither the suit nor the rank of the 2.
        assertThatThrownBy(() -> game.play("bob", c(THREE, SPADES))).isInstanceOf(IllegalMoveException.class);
    }

    @Test
    void drawingRefillsFromDiscardPile() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(NINE, SPADES), c(FIVE, SPADES)),
                FILLER, FILLER, List.of());

        game.play("alice", c(NINE, SPADES));
        List<Card> drawn = game.draw("bob");

        assertThat(drawn).containsExactly(c(NINE, HEARTS));
        assertThat(game.topCard()).isEqualTo(c(NINE, SPADES));
    }

    @Test
    void drawingStopsWhenNoCardsAreLeft() {
        Game game = game(c(NINE, HEARTS), List.of(c(TWO, HEARTS), c(FIVE, SPADES)), FILLER, FILLER, List.of());

        game.play("alice", c(TWO, HEARTS));

        assertThat(game.draw("bob")).containsExactly(c(NINE, HEARTS));
        assertThat(game.pendingDraw()).isZero();
    }
}
