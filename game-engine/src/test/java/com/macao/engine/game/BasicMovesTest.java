package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.Card;

import java.util.List;

import org.junit.jupiter.api.Test;

class BasicMovesTest {

    @Test
    void playsCardMatchingSuitOrRank() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(KING, HEARTS), c(FIVE, SPADES)),
                List.of(c(KING, SPADES), c(SIX, DIAMONDS)),
                FILLER, DRAW_PILE);

        game.play("alice", c(KING, HEARTS));
        game.play("bob", c(KING, SPADES));

        assertThat(game.topCard()).isEqualTo(c(KING, SPADES));
        assertThat(game.activeSuit()).contains(SPADES);
        assertThat(game.currentPlayer()).isEqualTo("carol");
        assertThat(game.hand("alice")).containsExactly(c(FIVE, SPADES));
    }

    @Test
    void rejectsNonMatchingCard() {
        Game game = game(c(NINE, HEARTS), List.of(c(KING, SPADES), c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.play("alice", c(KING, SPADES)))
                .isInstanceOf(IllegalMoveException.class);
        assertThat(game.hand("alice")).hasSize(2);
        assertThat(game.currentPlayer()).isEqualTo("alice");
    }

    @Test
    void rejectsMoveOutOfTurn() {
        Game game = game(c(NINE, HEARTS), FILLER, List.of(c(KING, HEARTS), c(FIVE, SPADES)), FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.play("bob", c(KING, HEARTS)))
                .isInstanceOf(IllegalMoveException.class);
        assertThat(game.hand("bob")).hasSize(2);
        assertThat(game.currentPlayer()).isEqualTo("alice");
    }

    @Test
    void rejectsDrawOutOfTurn() {
        Game game = game(c(NINE, HEARTS), FILLER, FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.draw("carol"))
                .isInstanceOf(IllegalMoveException.class);
        assertThat(game.hand("carol")).hasSize(2);
        assertThat(game.drawPileSize()).isEqualTo(DRAW_PILE.size());
        assertThat(game.currentPlayer()).isEqualTo("alice");
    }

    @Test
    void rejectsUnknownPlayer() {
        Game game = game(c(NINE, HEARTS), FILLER, FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.draw("mallory"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsCardNotInHand() {
        Game game = game(c(NINE, HEARTS), FILLER, FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.play("alice", c(KING, HEARTS)))
                .isInstanceOf(IllegalMoveException.class);
    }

    @Test
    void drawingTakesOneCardAndPassesTurn() {
        Game game = game(c(NINE, HEARTS), FILLER, FILLER, FILLER, DRAW_PILE);

        List<Card> drawn = game.draw("alice");

        assertThat(drawn).containsExactly(c(FIVE, CLUBS));
        assertThat(game.hand("alice")).hasSize(3);
        assertThat(game.currentPlayer()).isEqualTo("bob");
    }
}
