package com.macao.engine.card;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class ReplayShuffler implements Shuffler {

    private final Iterator<List<Card>> recorded;

    public ReplayShuffler(List<List<Card>> recorded) {
        this.recorded = List.copyOf(recorded).iterator();
    }

    @Override
    public List<Card> shuffle(List<Card> cards) {
        if (!recorded.hasNext()) {
            throw new IllegalStateException("No recorded shuffle left");
        }
        List<Card> order = recorded.next();
        if (!counts(order).equals(counts(cards))) {
            throw new IllegalStateException("The recorded shuffle does not hold the same cards");
        }
        return List.copyOf(order);
    }

    private static Map<Card, Integer> counts(List<Card> cards) {
        Map<Card, Integer> counts = new HashMap<>();
        cards.forEach(card -> counts.merge(card, 1, Integer::sum));
        return counts;
    }
}
