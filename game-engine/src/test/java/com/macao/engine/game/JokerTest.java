package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.Card;

import java.util.List;

import org.junit.jupiter.api.Test;

class JokerTest {

    private static final Card BLACK = Card.joker(BLACK_JOKER);
    private static final Card RED = Card.joker(RED_JOKER);

    @Test
    void blackJokerMakesNextPlayerDrawFive() {
        Game game = game(c(NINE, HEARTS), List.of(BLACK, c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", BLACK);

        assertThat(game.pendingDraw()).isEqualTo(5);
        assertThat(game.draw("bob")).hasSize(5);
    }

    @Test
    void redJokerMakesNextPlayerDrawTen() {
        Game game = game(c(NINE, HEARTS), List.of(RED, c(FIVE, SPADES)), FILLER, FILLER,
                List.of(c(FIVE, CLUBS), c(SIX, CLUBS), c(EIGHT, CLUBS), c(JACK, CLUBS), c(QUEEN, CLUBS),
                        c(KING, CLUBS), c(FIVE, DIAMONDS), c(SIX, DIAMONDS), c(EIGHT, DIAMONDS), c(JACK, DIAMONDS)));

        game.play("alice", RED);

        assertThat(game.pendingDraw()).isEqualTo(10);
        assertThat(game.draw("bob")).hasSize(10);
    }

    @Test
    void jokerCanBePlayedOnAnyCard() {
        Game game = game(c(NINE, HEARTS), List.of(BLACK, c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", BLACK);

        assertThat(game.topCard()).isEqualTo(BLACK);
        assertThat(game.activeSuit()).isEmpty();
    }

    @Test
    void onlyBlackCardsOrJokerCanBePlayedOnBlackJoker() {
        Game game = game(c(NINE, HEARTS),
                List.of(BLACK, c(FIVE, SPADES)),
                List.of(c(TWO, CLUBS), c(THREE, SPADES), c(TWO, HEARTS), c(THREE, DIAMONDS), RED),
                FILLER, DRAW_PILE);

        game.play("alice", BLACK);

        assertThat(game.canPlay(c(TWO, CLUBS))).isTrue();
        assertThat(game.canPlay(c(THREE, SPADES))).isTrue();
        assertThat(game.canPlay(c(TWO, HEARTS))).isFalse();
        assertThat(game.canPlay(c(THREE, DIAMONDS))).isFalse();
        assertThat(game.canPlay(RED)).isTrue();
    }

    @Test
    void onlyRedCardsOrJokerCanBePlayedOnRedJoker() {
        Game game = game(c(NINE, SPADES),
                List.of(RED, c(FIVE, SPADES)),
                List.of(c(TWO, HEARTS), c(THREE, DIAMONDS), c(TWO, CLUBS), BLACK),
                FILLER, DRAW_PILE);

        game.play("alice", RED);

        assertThat(game.canPlay(c(TWO, HEARTS))).isTrue();
        assertThat(game.canPlay(c(THREE, DIAMONDS))).isTrue();
        assertThat(game.canPlay(c(TWO, CLUBS))).isFalse();
        assertThat(game.canPlay(BLACK)).isTrue();
    }

    @Test
    void cardOfJokerColorSetsTheSuitAgain() {
        Game game = game(c(NINE, HEARTS),
                List.of(BLACK, c(FIVE, SPADES)),
                List.of(c(TWO, CLUBS), c(SIX, SPADES)),
                FILLER, DRAW_PILE);

        game.play("alice", BLACK);
        game.play("bob", c(TWO, CLUBS));

        assertThat(game.activeSuit()).contains(CLUBS);
        assertThat(game.pendingDraw()).isEqualTo(7);
    }

    @Test
    void jokersStackWithOtherAttacks() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(TWO, HEARTS), c(FIVE, SPADES)),
                List.of(RED, c(SIX, SPADES)),
                List.of(c(THREE, HEARTS), c(SEVEN, SPADES)),
                DRAW_PILE);

        game.play("alice", c(TWO, HEARTS));
        game.play("bob", RED);
        game.play("carol", c(THREE, HEARTS));

        assertThat(game.pendingDraw()).isEqualTo(15);
        assertThat(game.currentPlayer()).isEqualTo("alice");
    }

    @Test
    void jokerCanBePlayedOnJoker() {
        Game game = game(c(NINE, HEARTS),
                List.of(BLACK, c(FIVE, SPADES)),
                List.of(RED, c(SIX, SPADES)),
                FILLER, DRAW_PILE);

        game.play("alice", BLACK);
        game.play("bob", RED);

        assertThat(game.topCard()).isEqualTo(RED);
        assertThat(game.pendingDraw()).isEqualTo(15);
        assertThat(game.canPlay(c(TWO, HEARTS))).isTrue();
        assertThat(game.canPlay(c(TWO, CLUBS))).isFalse();
    }

    @Test
    void jokerOfSameColorCanFollowSeven() {
        Game game = game(c(NINE, CLUBS), List.of(c(SEVEN, CLUBS), BLACK, c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", List.of(c(SEVEN, CLUBS), BLACK), null);

        assertThat(game.topCard()).isEqualTo(BLACK);
        assertThat(game.pendingDraw()).isEqualTo(5);
        assertThat(game.hand("alice")).containsExactly(c(FIVE, SPADES));
    }

    @Test
    void jokerOfOtherColorCannotFollowSeven() {
        Game game = game(c(NINE, CLUBS), List.of(c(SEVEN, CLUBS), RED, c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.play("alice", List.of(c(SEVEN, CLUBS), RED), null))
                .isInstanceOf(IllegalMoveException.class);
    }
}
