package com.macao.engine.card;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class DeckTest {

    @Test
    void hasFiftyFourDistinctCardsWithTwoJokers() {
        List<Card> deck = Deck.standard();

        assertThat(deck).hasSize(54).doesNotHaveDuplicates();
        assertThat(deck).filteredOn(card -> card.rank().isJoker())
                .containsExactlyInAnyOrder(Card.joker(Rank.BLACK_JOKER), Card.joker(Rank.RED_JOKER));
    }
}
