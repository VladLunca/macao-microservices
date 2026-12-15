package com.macao.playerstatsservice.services;

import static org.springframework.data.mongodb.core.aggregation.Aggregation.group;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.match;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregation;
import static org.springframework.data.mongodb.core.aggregation.Aggregation.unwind;
import static org.springframework.data.mongodb.core.query.Criteria.where;

import com.macao.playerstatsservice.documents.GameRecord;
import com.macao.playerstatsservice.dto.PlayerStats;
import com.macao.playerstatsservice.repositories.GameRecordRepository;
import java.util.List;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.BooleanOperators;
import org.springframework.data.mongodb.core.aggregation.ComparisonOperators;
import org.springframework.data.mongodb.core.aggregation.ConditionalOperators;
import org.springframework.stereotype.Service;

@Service
public class StatsService {

    private final MongoTemplate mongo;
    private final GameRecordRepository games;

    public StatsService(MongoTemplate mongo, GameRecordRepository games) {
        this.mongo = mongo;
        this.games = games;
    }

    public PlayerStats statsFor(String playerId) {
        Totals totals = totals(playerId);
        List<GameRecord> recent = games.findTop10ByPlayersPlayerIdOrderByEndedAtDesc(playerId);
        String name = recent.isEmpty() ? null : seatOf(recent.getFirst(), playerId).name();
        double winRate = totals.gamesPlayed() == 0 ? 0 : (double) totals.wins() / totals.gamesPlayed();
        return new PlayerStats(playerId, name, totals.gamesPlayed(), totals.wins(), totals.abandoned(), winRate,
                recent.stream().map(game -> recentGame(game, playerId)).toList());
    }

    private Totals totals(String playerId) {
        var abandoned = ComparisonOperators.valueOf("players.abandoned").equalToValue(true);
        var won = BooleanOperators.And.and(
                ComparisonOperators.valueOf("winner").equalToValue(playerId),
                ComparisonOperators.valueOf("players.abandoned").equalToValue(false));

        Aggregation aggregation = newAggregation(
                match(where("players.playerId").is(playerId)),
                unwind("players"),
                match(where("players.playerId").is(playerId)),
                group()
                        .count().as("gamesPlayed")
                        .sum(ConditionalOperators.when(won).then(1).otherwise(0)).as("wins")
                        .sum(ConditionalOperators.when(abandoned).then(1).otherwise(0)).as("abandoned"));

        Totals totals = mongo.aggregate(aggregation, GameRecord.class, Totals.class).getUniqueMappedResult();
        return totals == null ? new Totals(0, 0, 0) : totals;
    }

    private PlayerStats.RecentGame recentGame(GameRecord game, String playerId) {
        GameRecord.Player seat = seatOf(game, playerId);
        List<String> opponents = game.players().stream()
                .filter(player -> !player.playerId().equals(playerId))
                .map(GameRecord.Player::name)
                .toList();
        boolean won = playerId.equals(game.winner()) && !seat.abandoned();
        return new PlayerStats.RecentGame(game.gameId(), game.endedAt(), won, seat.abandoned(), seat.cardsLeft(),
                opponents);
    }

    private GameRecord.Player seatOf(GameRecord game, String playerId) {
        return game.players().stream()
                .filter(player -> player.playerId().equals(playerId))
                .findFirst()
                .orElseThrow();
    }

    private record Totals(int gamesPlayed, int wins, int abandoned) {
    }
}
