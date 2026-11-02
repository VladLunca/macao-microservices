package com.macao.engine.card;

import java.util.Objects;

/** A playing card. Jokers have a null suit, every other card has one. */
public record Card(Rank rank, Suit suit) {

    public Card {
        Objects.requireNonNull(rank, "rank");
        if (rank.isJoker() != (suit == null)) {
            throw new IllegalArgumentException(rank.isJoker() ? "A joker has no suit" : "A " + rank + " needs a suit");
        }
    }

    public static Card joker(Rank rank) {
        return new Card(rank, null);
    }

    public Color color() {
        return rank.isJoker() ? rank.jokerColor() : suit.color();
    }

    @Override
    public String toString() {
        return rank.isJoker() ? rank.toString() : rank + " of " + suit;
    }
}
