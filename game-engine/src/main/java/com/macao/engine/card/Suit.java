package com.macao.engine.card;

public enum Suit {
    HEARTS(Color.RED), DIAMONDS(Color.RED), CLUBS(Color.BLACK), SPADES(Color.BLACK);

    private final Color color;

    Suit(Color color) {
        this.color = color;
    }

    public Color color() {
        return color;
    }
}
