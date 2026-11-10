package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class SevenTest {

    @Test
    void sevenAllowsOneCardOfItsSuit() {
        Game game = game(c(NINE, CLUBS),
                List.of(c(SEVEN, CLUBS), c(QUEEN, CLUBS), c(SIX, SPADES)),
                FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(SEVEN, CLUBS), c(QUEEN, CLUBS)), null);

        assertThat(game.topCard()).isEqualTo(c(QUEEN, CLUBS));
        assertThat(game.hand("alice")).containsExactly(c(SIX, SPADES));
        assertThat(game.currentPlayer()).isEqualTo("bob");
    }

    @Test
    void sevenAllowsAllCardsOfTheSameRank() {
        Game game = game(c(NINE, CLUBS),
                List.of(c(SEVEN, CLUBS), c(QUEEN, CLUBS), c(QUEEN, HEARTS), c(QUEEN, DIAMONDS),
                        c(QUEEN, SPADES), c(SIX, SPADES)),
                FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(SEVEN, CLUBS), c(QUEEN, CLUBS), c(QUEEN, HEARTS),
                c(QUEEN, DIAMONDS), c(QUEEN, SPADES)), null);

        assertThat(game.topCard()).isEqualTo(c(QUEEN, SPADES));
        assertThat(game.activeSuit()).contains(SPADES);
        assertThat(game.hand("alice")).containsExactly(c(SIX, SPADES));
    }

    @Test
    void cardsAfterTheFirstMustHaveItsRank() {
        Game game = game(c(NINE, CLUBS),
                List.of(c(SEVEN, CLUBS), c(QUEEN, CLUBS), c(KING, CLUBS), c(SIX, SPADES)),
                FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.play("alice", List.of(c(SEVEN, CLUBS), c(QUEEN, CLUBS), c(KING, CLUBS)), null))
                .isInstanceOf(IllegalMoveException.class);
        assertThat(game.hand("alice")).hasSize(4);
    }

    @Test
    void sevenPlayedAloneDrawsOneCard() {
        Game game = game(c(NINE, HEARTS), List.of(c(SEVEN, HEARTS), c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", c(SEVEN, HEARTS));

        assertThat(game.hand("alice")).containsExactly(c(FIVE, SPADES), c(FIVE, CLUBS));
        assertThat(game.topCard()).isEqualTo(c(SEVEN, HEARTS));
        assertThat(game.currentPlayer()).isEqualTo("bob");
    }

    @Test
    void sevenAsLastCardStillDrawsAndDoesNotWin() {
        Game game = game(c(NINE, HEARTS), List.of(c(SEVEN, HEARTS)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", c(SEVEN, HEARTS));

        assertThat(game.isFinished()).isFalse();
        assertThat(game.hand("alice")).containsExactly(c(FIVE, CLUBS));
        assertThat(game.currentPlayer()).isEqualTo("bob");
    }

    @Test
    void sevenWithFollowUpAsLastCardsWins() {
        Game game = game(c(NINE, HEARTS), List.of(c(SEVEN, HEARTS), c(KING, HEARTS)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(SEVEN, HEARTS), c(KING, HEARTS)), null);

        assertThat(game.winner()).contains("alice");
    }

    @Test
    void firstCardAfterSevenMustHaveItsSuit() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(SEVEN, HEARTS), c(KING, SPADES), c(KING, HEARTS)),
                FILLER, FILLER, DRAW_PILE);

        // The king of hearts is fine as a follow-up, but it cannot open the combination.
        assertThatThrownBy(() -> game.play("alice", List.of(c(SEVEN, HEARTS), c(KING, SPADES), c(KING, HEARTS)), null))
                .isInstanceOf(IllegalMoveException.class);
        assertThat(game.hand("alice")).hasSize(3);
    }

    @Test
    void onlySevenAllowsCardsOfAnotherRank() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(KING, HEARTS), c(FIVE, HEARTS), c(SIX, SPADES)),
                FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.play("alice", List.of(c(KING, HEARTS), c(FIVE, HEARTS)), null))
                .isInstanceOf(IllegalMoveException.class);
    }

    @Test
    void lastCardAfterSevenKeepsItsEffect() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(SEVEN, HEARTS), c(TWO, HEARTS), c(FIVE, SPADES)),
                FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(SEVEN, HEARTS), c(TWO, HEARTS)), null);

        assertThat(game.pendingDraw()).isEqualTo(2);
    }
}
