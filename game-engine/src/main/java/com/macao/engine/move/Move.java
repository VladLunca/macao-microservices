package com.macao.engine.move;

import com.macao.engine.card.Card;
import com.macao.engine.card.Suit;
import java.util.List;

/**
 * Everything a player can do on their turn, as data: it can be listed, sent over the network,
 * stored in a game log and replayed. Sealed, so a switch over it must handle every kind.
 */
public sealed interface Move {


    record Play(List<Card> cards, Suit chosenSuit) implements Move {

        public Play {
            if (cards == null || cards.isEmpty()) {
                throw new IllegalArgumentException("A play needs at least one card");
            }
            cards = List.copyOf(cards);
        }

        public static Play of(Card card) {
            return new Play(List.of(card), null);
        }
    }

    record Draw() implements Move {
    }
}
