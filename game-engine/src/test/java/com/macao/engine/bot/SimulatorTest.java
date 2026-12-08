package com.macao.engine.bot;

import static org.assertj.core.api.Assertions.assertThat;

import com.macao.engine.card.RandomShuffler;
import com.macao.engine.card.ReplayShuffler;
import com.macao.engine.card.Shuffler;
import com.macao.engine.game.Game;
import java.util.LinkedHashMap;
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
    void theLogReplaysToTheSameEndWithoutTheSeed() {
        Simulator.Result result = simulator.play(randomBots(3, 5), 5);

        Game original = replay(result, new RandomShuffler(new Random(5)));
        Game replayed = replay(result, new ReplayShuffler(result.shuffles()));

        assertThat(replayed.winner()).contains(result.winner());
        for (String player : replayed.players()) {
            assertThat(replayed.viewFor(player)).isEqualTo(original.viewFor(player));
        }
    }

    @Test
    void everySimulatedGameReplaysFromItsLog() {
        int withReshuffles = 0;
        for (long seed = 0; seed < 200; seed++) {
            int players = Game.MIN_PLAYERS + (int) (seed % (Game.MAX_PLAYERS - Game.MIN_PLAYERS + 1));
            Simulator.Result result = simulator.play(randomBots(players, seed), seed);

            Game replayed = replay(result, new ReplayShuffler(result.shuffles()));

            assertThat(replayed.winner()).as("seed %d", seed).contains(result.winner());
            withReshuffles += result.shuffles().size() > 1 ? 1 : 0;
        }
        assertThat(withReshuffles).isPositive();
    }

    @Test
    void stopsAtTheTurnLimit() {
        Simulator.Result result = new Simulator(10).play(randomBots(4, 1), 1);

        assertThat(result.isFinished()).isFalse();
        assertThat(result.log()).hasSize(10);
    }

    private static Game replay(Simulator.Result result, Shuffler shuffler) {
        Game game = Game.start(result.players(), shuffler);
        result.log().forEach(turn -> game.apply(turn.playerId(), turn.move()));
        return game;
    }

    private static SequencedMap<String, BotStrategy> randomBots(int count, long seed) {
        SequencedMap<String, BotStrategy> bots = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            bots.put("bot-" + i, new RandomBot(new Random(seed * 31 + i)));
        }
        return bots;
    }
}
