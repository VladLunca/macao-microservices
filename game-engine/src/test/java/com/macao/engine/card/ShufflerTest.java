package com.macao.engine.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ShufflerTest {

    private final List<Card> deck = Deck.standard();

    @Test
    void randomShufflerKeepsTheCardsAndTheInput() {
        List<Card> input = List.copyOf(deck);

        List<Card> shuffled = new RandomShuffler(new Random(1)).shuffle(input);

        assertThat(shuffled).containsExactlyInAnyOrderElementsOf(deck).isNotEqualTo(deck);
        assertThat(input).isEqualTo(deck);
    }

    @Test
    void randomShufflerWithTheSameSeedGivesTheSameOrder() {
        assertThat(new RandomShuffler(new Random(42)).shuffle(deck))
                .isEqualTo(new RandomShuffler(new Random(42)).shuffle(deck));
    }

    @Test
    void recordingShufflerReportsEveryOrderItGives() {
        List<List<Card>> recorded = new ArrayList<>();
        Shuffler shuffler = new RecordingShuffler(new RandomShuffler(new Random(1)), recorded::add);

        List<Card> first = shuffler.shuffle(deck);
        List<Card> second = shuffler.shuffle(deck.subList(0, 10));

        assertThat(recorded).containsExactly(first, second);
    }

    @Test
    void replayShufflerGivesBackTheRecordedOrders() {
        List<Card> first = new RandomShuffler(new Random(1)).shuffle(deck);
        List<Card> second = new RandomShuffler(new Random(2)).shuffle(deck);
        Shuffler replay = new ReplayShuffler(List.of(first, second));

        assertThat(replay.shuffle(deck)).isEqualTo(first);
        assertThat(replay.shuffle(deck)).isEqualTo(second);
    }

    @Test
    void replayShufflerRejectsADifferentSetOfCards() {
        Shuffler replay = new ReplayShuffler(List.of(deck.subList(0, 10)));

        assertThatThrownBy(() -> replay.shuffle(deck.subList(10, 20)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void replayShufflerFailsWhenTheLogRunsOut() {
        Shuffler replay = new ReplayShuffler(List.of(deck));
        replay.shuffle(deck);

        assertThatThrownBy(() -> replay.shuffle(deck))
                .isInstanceOf(IllegalStateException.class).hasMessage("No recorded shuffle left");
    }
}
