package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;

import com.macao.engine.card.Card;
import com.macao.engine.card.Rank;
import com.macao.engine.card.Suit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Shared helpers for building games in a fixed state. */
final class GameFixtures {

    /** Two plain cards for players whose hand does not matter. */
    static final List<Card> FILLER = List.of(c(NINE, CLUBS), c(TEN, CLUBS));

    static final List<Card> DRAW_PILE = List.of(
            c(FIVE, CLUBS), c(SIX, CLUBS), c(EIGHT, CLUBS), c(JACK, CLUBS), c(QUEEN, CLUBS), c(KING, CLUBS));

    private GameFixtures() {
    }

    static Card c(Rank rank, Suit suit) {
        return new Card(rank, suit);
    }

    /** A three-player game where alice moves first, then bob, then carol. */
    static Game game(Card top, List<Card> alice, List<Card> bob, List<Card> carol, List<Card> drawPile) {
        Map<String, List<Card>> hands = new LinkedHashMap<>();
        hands.put("alice", alice);
        hands.put("bob", bob);
        hands.put("carol", carol);
        return Game.of(hands, top, drawPile);
    }
}
