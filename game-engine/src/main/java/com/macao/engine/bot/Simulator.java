package com.macao.engine.bot;

import com.macao.engine.card.Card;
import com.macao.engine.card.RandomShuffler;
import com.macao.engine.card.RecordingShuffler;
import com.macao.engine.game.Game;
import com.macao.engine.move.Move;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.SequencedMap;

public final class Simulator {

    private final int maxTurns;

    public Simulator(int maxTurns) {
        this.maxTurns = maxTurns;
    }

    public Result play(SequencedMap<String, BotStrategy> bots, long seed) {
        List<String> players = List.copyOf(bots.sequencedKeySet());
        List<List<Card>> shuffles = new ArrayList<>();
        Game game = Game.start(players,
                new RecordingShuffler(new RandomShuffler(new Random(seed)), shuffles::add));
        List<Turn> log = new ArrayList<>();

        while (!game.isFinished() && log.size() < maxTurns) {
            String player = game.currentPlayer();
            Move move = bots.get(player).choose(game.viewFor(player), game.legalMoves(player));
            game.apply(player, move);
            log.add(new Turn(player, move));
        }
        return new Result(seed, players, shuffles, game.winner().orElse(null), log);
    }

    public record Turn(String playerId, Move move) {
    }

    public record Result(long seed, List<String> players, List<List<Card>> shuffles, String winner, List<Turn> log) {

        public Result {
            players = List.copyOf(players);
            shuffles = List.copyOf(shuffles);
            log = List.copyOf(log);
        }

        public boolean isFinished() {
            return winner != null;
        }
    }
}
