package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class AceTest {

    @Test
    void aceChangesSuit() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(ACE, HEARTS), c(FIVE, SPADES)),
                List.of(c(KING, SPADES), c(KING, HEARTS)),
                FILLER, DRAW_PILE);

        game.play("alice", List.of(c(ACE, HEARTS)), SPADES);

        assertThat(game.activeSuit()).contains(SPADES);
        assertThatThrownBy(() -> game.play("bob", c(KING, HEARTS))).isInstanceOf(IllegalMoveException.class);
        game.play("bob", c(KING, SPADES));
    }

    @Test
    void aceRequiresChosenSuit() {
        Game game = game(c(NINE, HEARTS), List.of(c(ACE, HEARTS), c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.play("alice", c(ACE, HEARTS))).isInstanceOf(IllegalMoveException.class);
    }

    @Test
    void aceCanBePlayedOnAce() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(ACE, HEARTS), c(FIVE, SPADES)),
                List.of(c(ACE, CLUBS), c(SIX, SPADES)),
                FILLER, DRAW_PILE);

        game.play("alice", List.of(c(ACE, HEARTS)), DIAMONDS);
        game.play("bob", List.of(c(ACE, CLUBS)), SPADES);

        assertThat(game.activeSuit()).contains(SPADES);
    }
}
