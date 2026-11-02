package com.macao.engine.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CardTest {

    @Test
    void jokerHasNoSuit() {
        assertThatThrownBy(() -> new Card(Rank.BLACK_JOKER, Suit.SPADES)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void regularCardNeedsSuit() {
        assertThatThrownBy(() -> new Card(Rank.KING, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void printsReadableName() {
        assertThat(new Card(Rank.QUEEN, Suit.CLUBS)).hasToString("QUEEN of CLUBS");
        assertThat(Card.joker(Rank.RED_JOKER)).hasToString("RED_JOKER");
    }
}
