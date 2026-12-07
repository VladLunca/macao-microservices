package com.macao.engine.bot;

import static org.assertj.core.api.Assertions.assertThat;

import com.macao.engine.game.Game;
import com.macao.engine.move.Move;
import com.macao.engine.view.PlayerView;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RandomBotTest {

    private final Game game = Game.start(List.of("alice", "bob"), new Random(7));
    private final PlayerView view = game.viewFor("alice");
    private final List<Move> legalMoves = game.legalMoves("alice");

    @Test
    void alwaysChoosesALegalMove() {
        RandomBot bot = new RandomBot(new Random(1));

        for (int i = 0; i < 100; i++) {
            assertThat(legalMoves).contains(bot.choose(view, legalMoves));
        }
    }

    @Test
    void eventuallyChoosesEveryLegalMove() {
        RandomBot bot = new RandomBot(new Random(1));
        Set<Move> chosen = new HashSet<>();

        for (int i = 0; i < 1000; i++) {
            chosen.add(bot.choose(view, legalMoves));
        }

        assertThat(chosen).containsExactlyInAnyOrderElementsOf(legalMoves);
    }

    @Test
    void theSameSeedMakesTheSameChoices() {
        RandomBot first = new RandomBot(new Random(42));
        RandomBot second = new RandomBot(new Random(42));

        for (int i = 0; i < 100; i++) {
            assertThat(first.choose(view, legalMoves)).isEqualTo(second.choose(view, legalMoves));
        }
    }
}
