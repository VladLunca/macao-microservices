package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class SameRankTest {

    @Test
    void playsSeveralCardsOfTheSameRankAndTheLastSetsTheSuit() {
        Game game = game(c(NINE, SPADES),
                List.of(c(QUEEN, SPADES), c(QUEEN, HEARTS), c(FIVE, CLUBS)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(QUEEN, SPADES), c(QUEEN, HEARTS)), null);

        assertThat(game.topCard()).isEqualTo(c(QUEEN, HEARTS));
        assertThat(game.activeSuit()).contains(HEARTS);
        assertThat(game.hand("alice")).containsExactly(c(FIVE, CLUBS));
        assertThat(game.currentPlayer()).isEqualTo("bob");
    }

    @Test
    void theFirstCardMustBePlayable() {
        Game game = game(c(NINE, SPADES),
                List.of(c(QUEEN, HEARTS), c(QUEEN, SPADES), c(FIVE, CLUBS)), FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.play("alice", List.of(c(QUEEN, HEARTS), c(QUEEN, SPADES)), null))
                .isInstanceOf(IllegalMoveException.class);
    }

    @Test
    void everyAttackCardCounts() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(TWO, HEARTS), c(TWO, SPADES), c(FIVE, CLUBS)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(TWO, HEARTS), c(TWO, SPADES)), null);

        assertThat(game.pendingDraw()).isEqualTo(4);
    }

    @Test
    void anAttackCanBeAnsweredWithSeveralCards() {
        Game game = game(c(NINE, HEARTS), List.of(c(TWO, HEARTS), c(FIVE, CLUBS)),
                List.of(c(TWO, SPADES), c(TWO, CLUBS), c(SIX, CLUBS)), FILLER, DRAW_PILE);

        game.play("alice", c(TWO, HEARTS));
        game.play("bob", List.of(c(TWO, SPADES), c(TWO, CLUBS)), null);

        assertThat(game.pendingDraw()).isEqualTo(6);
        assertThat(game.currentPlayer()).isEqualTo("carol");
    }

    @Test
    void severalAcesChooseOneSuit() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(ACE, HEARTS), c(ACE, SPADES), c(FIVE, CLUBS)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(ACE, HEARTS), c(ACE, SPADES)), DIAMONDS);

        assertThat(game.activeSuit()).contains(DIAMONDS);
    }

    @Test
    void severalFoursSkipOnlyTheNextPlayer() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(FOUR, HEARTS), c(FOUR, SPADES), c(FOUR, CLUBS), c(FIVE, CLUBS)),
                FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(FOUR, HEARTS), c(FOUR, SPADES), c(FOUR, CLUBS)), null);

        assertThat(game.currentPlayer()).isEqualTo("carol");
    }

    @Test
    void aGroupOfSevensDrawsOneCard() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(SEVEN, HEARTS), c(SEVEN, SPADES), c(FIVE, CLUBS)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(SEVEN, HEARTS), c(SEVEN, SPADES)), null);

        assertThat(game.hand("alice")).hasSize(2);
        assertThat(game.activeSuit()).contains(SPADES);
    }

    @Test
    void aGroupOfSevensContinuesWithTheSuitOfTheLastSeven() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(SEVEN, HEARTS), c(SEVEN, SPADES), c(QUEEN, SPADES), c(QUEEN, HEARTS), c(FIVE, CLUBS)),
                FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(SEVEN, HEARTS), c(SEVEN, SPADES), c(QUEEN, SPADES), c(QUEEN, HEARTS)), null);

        assertThat(game.hand("alice")).containsExactly(c(FIVE, CLUBS));
        assertThat(game.activeSuit()).contains(HEARTS);
    }

    @Test
    void aGroupOfSevensCannotContinueWithTheSuitOfAnEarlierSeven() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(SEVEN, HEARTS), c(SEVEN, SPADES), c(QUEEN, HEARTS), c(FIVE, CLUBS)),
                FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.play("alice",
                List.of(c(SEVEN, HEARTS), c(SEVEN, SPADES), c(QUEEN, HEARTS)), null))
                .isInstanceOf(IllegalMoveException.class);
    }

    @Test
    void attackCardsAfterASevenAllCount() {
        Game game = game(c(NINE, CLUBS),
                List.of(c(SEVEN, CLUBS), c(TWO, CLUBS), c(TWO, HEARTS), c(FIVE, CLUBS)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(SEVEN, CLUBS), c(TWO, CLUBS), c(TWO, HEARTS)), null);

        assertThat(game.pendingDraw()).isEqualTo(4);
    }
}
