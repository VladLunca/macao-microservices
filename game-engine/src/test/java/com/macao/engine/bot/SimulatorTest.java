package com.macao.engine.bot;

import static org.assertj.core.api.Assertions.assertThat;

import com.macao.engine.game.Game;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;
import java.util.SequencedMap;
import org.junit.jupiter.api.Test;

class SimulatorTest {

    private final Simulator simulator = new Simulator(10_000);

    @Test
    void thousandRandomGamesAllFinish() {
        for (long seed = 0; seed < 1000; seed++) {
            int players = Game.MIN_PLAYERS + (int) (seed % (Game.MAX_PLAYERS - Game.MIN_PLAYERS + 1));

            Simulator.Result result = simulator.play(randomBots(players, seed), seed);

            assertThat(result.isFinished()).as("seed %d with %d players", seed, players).isTrue();
        }
    }

    @Test
    void theSameSeedPlaysTheSameGame() {
        Simulator.Result first = simulator.play(randomBots(4, 99), 99);
        Simulator.Result second = simulator.play(randomBots(4, 99), 99);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theLogReplaysToTheSameEnd() {
        Simulator.Result result = simulator.play(randomBots(3, 5), 5);
        Game replay = Game.start(List.of("bot-0", "bot-1", "bot-2"), new Random(5));

        result.log().forEach(turn -> replay.apply(turn.playerId(), turn.move()));

        assertThat(replay.winner()).contains(result.winner());
    }

    @Test
    void stopsAtTheTurnLimit() {
        Simulator.Result result = new Simulator(10).play(randomBots(4, 1), 1);

        assertThat(result.isFinished()).isFalse();
        assertThat(result.log()).hasSize(10);
    }

    private static SequencedMap<String, BotStrategy> randomBots(int count, long seed) {
        SequencedMap<String, BotStrategy> bots = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            bots.put("bot-" + i, new RandomBot(new Random(seed * 31 + i)));
        }
        return bots;
    }
}
