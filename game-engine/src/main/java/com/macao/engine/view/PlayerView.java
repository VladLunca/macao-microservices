package com.macao.engine.view;

import com.macao.engine.card.Card;
import com.macao.engine.card.Suit;
import java.util.List;

public record PlayerView(
        String playerId,
        List<Card> hand,
        Card topCard,
        Suit activeSuit,
        int pendingDraw,
        List<Opponent> opponents,
        int drawPileSize,
        String currentPlayer,
        String winner) {

    public PlayerView {
        hand = List.copyOf(hand);
        opponents = List.copyOf(opponents);
    }

    public boolean isMyTurn() {
        return winner == null && playerId.equals(currentPlayer);
    }

    public record Opponent(String playerId, int cardCount) {
    }
}
