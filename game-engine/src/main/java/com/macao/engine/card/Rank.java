package com.macao.engine.card;

public enum Rank {
    TWO, THREE, FOUR, FIVE, SIX, SEVEN, EIGHT, NINE, TEN, JACK, QUEEN, KING, ACE, BLACK_JOKER, RED_JOKER;

    /** Cards the next player must draw unless they answer with another attack card. */
    public int attackValue() {
        return switch (this) {
            case TWO -> 2;
            case THREE -> 3;
            case BLACK_JOKER -> 5;
            case RED_JOKER -> 10;
            default -> 0;
        };
    }

    public boolean isAttack() {
        return attackValue() > 0;
    }

    /** Jokers have no suit, only a color. */
    public boolean isJoker() {
        return this == BLACK_JOKER || this == RED_JOKER;
    }

    /** The color of a joker. */
    public Color jokerColor() {
        return switch (this) {
            case BLACK_JOKER -> Color.BLACK;
            case RED_JOKER -> Color.RED;
            default -> throw new IllegalStateException(this + " is not a joker");
        };
    }

    public boolean isSpecial() {
        return isAttack() || this == FOUR || this == SEVEN || this == ACE;
    }
}
