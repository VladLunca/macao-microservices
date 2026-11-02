package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.Card;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FourTest {

    @Test
    void fourSkipsNextPlayer() {
        Game game = game(c(NINE, HEARTS), List.of(c(FOUR, HEARTS), c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", c(FOUR, HEARTS));

        assertThat(game.currentPlayer()).isEqualTo("carol");
    }

    @Test
    void skippedPlayerCannotMove() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(FOUR, HEARTS), c(FIVE, SPADES)),
                List.of(c(KING, HEARTS), c(SIX, SPADES)),
                FILLER, DRAW_PILE);

        game.play("alice", c(FOUR, HEARTS));

        assertThatThrownBy(() -> game.play("bob", c(KING, HEARTS))).isInstanceOf(IllegalMoveException.class);
        assertThatThrownBy(() -> game.draw("bob")).isInstanceOf(IllegalMoveException.class);
    }

    @Test
    void fourInTwoPlayerGameGivesAnotherTurn() {
        Map<String, List<Card>> hands = new LinkedHashMap<>();
        hands.put("alice", List.of(c(FOUR, HEARTS), c(FIVE, SPADES)));
        hands.put("bob", FILLER);
        Game game = Game.of(hands, c(NINE, HEARTS), DRAW_PILE);

        game.play("alice", c(FOUR, HEARTS));

        assertThat(game.currentPlayer()).isEqualTo("alice");
    }
}
