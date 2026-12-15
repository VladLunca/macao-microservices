package com.macao.playerstatsservice.dto;

import java.time.Instant;
import java.util.List;

public record PlayerStats(
        String playerId,
        String name,
        int gamesPlayed,
        int wins,
        int abandoned,
        double winRate,
        List<RecentGame> recentGames) {

    public record RecentGame(
            String gameId,
            Instant endedAt,
            boolean won,
            boolean abandoned,
            int cardsLeft,
            List<String> opponents) {
    }
}
