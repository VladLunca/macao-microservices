package com.macao.engine.card;

import java.util.ArrayList;
import java.util.List;

public final class Deck {

    private Deck() {
    }

    /** A standard 54-card deck with two jokers, unshuffled. */
    public static List<Card> standard() {
        List<Card> cards = new ArrayList<>(54);
        for (Suit suit : Suit.values()) {
            for (Rank rank : Rank.values()) {
                if (!rank.isJoker()) {
                    cards.add(new Card(rank, suit));
                }
            }
        }
        cards.add(Card.joker(Rank.BLACK_JOKER));
        cards.add(Card.joker(Rank.RED_JOKER));
        return cards;
    }
}
