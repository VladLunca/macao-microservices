package com.macao.gameservice.domain;

import com.macao.engine.card.Card;
import com.macao.engine.card.RecordingShuffler;
import com.macao.engine.card.Shuffler;
import com.macao.engine.game.Game;
import com.macao.engine.move.Move;
import com.macao.engine.view.PlayerView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class GameSession {

    private final String gameId;
    private final List<Player> players;
    private final List<List<Card>> shuffles = new ArrayList<>();
    private final List<Turn> turns = new ArrayList<>();
    private final Set<String> botControlled = new HashSet<>();
    private final Game game;

    private GameSession(String gameId, List<Player> players, Shuffler shuffler) {
        this.gameId = gameId;
        this.players = List.copyOf(players);
        this.game = Game.start(players.stream().map(Player::playerId).toList(),
                new RecordingShuffler(shuffler, shuffles::add));
        players.stream().filter(Player::bot).map(Player::playerId).forEach(botControlled::add);
    }

    public static GameSession start(String gameId, List<Player> players, Shuffler shuffler) {
        return new GameSession(gameId, players, shuffler);
    }

    public String gameId() {
        return gameId;
    }

    public List<Player> players() {
        return players;
    }

    public boolean hasPlayer(String playerId) {
        return players.stream().anyMatch(player -> player.playerId().equals(playerId));
    }

    public synchronized boolean isBotControlled(String playerId) {
        return botControlled.contains(playerId);
    }

    public synchronized void takeOver(String playerId) {
        requirePlayer(playerId);
        botControlled.add(playerId);
    }

    public synchronized void giveBack(String playerId) {
        Player player = requirePlayer(playerId);
        if (!player.bot()) {
            botControlled.remove(playerId);
        }
    }

    public synchronized Optional<Turn> lastTurn() {
        return turns.isEmpty() ? Optional.empty() : Optional.of(turns.getLast());
    }

    public synchronized int turnCount() {
        return turns.size();
    }

    public synchronized void apply(String playerId, Move move) {
        game.apply(playerId, move);
        turns.add(new Turn(playerId, move));
    }

    public synchronized PlayerView viewFor(String playerId) {
        return game.viewFor(playerId);
    }

    public synchronized List<Move> legalMoves(String playerId) {
        return game.legalMoves(playerId);
    }

    public synchronized String currentPlayer() {
        return game.currentPlayer();
    }

    public synchronized boolean isFinished() {
        return game.isFinished();
    }

    public synchronized Optional<String> winner() {
        return game.winner();
    }

    public synchronized List<List<Card>> shuffles() {
        return List.copyOf(shuffles);
    }

    public synchronized List<Turn> turns() {
        return List.copyOf(turns);
    }

    private Player requirePlayer(String playerId) {
        return players.stream().filter(player -> player.playerId().equals(playerId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown player " + playerId));
    }

    public record Turn(String playerId, Move move) {
    }
}
