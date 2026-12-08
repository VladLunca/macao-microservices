package com.macao.engine.card;

import java.util.List;
import java.util.function.Consumer;

public final class RecordingShuffler implements Shuffler {

    private final Shuffler inner;
    private final Consumer<List<Card>> onShuffle;

    public RecordingShuffler(Shuffler inner, Consumer<List<Card>> onShuffle) {
        this.inner = inner;
        this.onShuffle = onShuffle;
    }

    @Override
    public List<Card> shuffle(List<Card> cards) {
        List<Card> shuffled = List.copyOf(inner.shuffle(cards));
        onShuffle.accept(shuffled);
        return shuffled;
    }
}
