package com.macao.playerstatsservice.services;

import static org.assertj.core.api.Assertions.assertThat;

import com.macao.playerstatsservice.IntegrationTest;
import com.macao.playerstatsservice.documents.GameRecord;
import com.macao.playerstatsservice.dto.PlayerStats;
import com.macao.playerstatsservice.repositories.GameRecordRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class StatsServiceTest extends IntegrationTest {

    private static final Instant START = Instant.parse("2026-12-15T10:00:00Z");

    @Autowired
    private StatsService stats;

    @Autowired
    private GameRecordRepository games;

    @BeforeEach
    void clean() {
        games.deleteAll();
    }

    @Test
    void aPlayerWithoutGamesHasEmptyStats() {
        PlayerStats result = stats.statsFor("1");

        assertThat(result).isEqualTo(new PlayerStats("1", null, 0, 0, 0, 0, List.of()));
    }

    @Test
    void winsDoNotCountWhenABotFinishedTheGame() {
        games.save(game("won", 1, "1", seat("1", false, 0), seat("2", false, 4)));
        games.save(game("lost", 2, "2", seat("1", false, 2), seat("2", false, 0)));
        games.save(game("left-bot-won", 3, "1", seat("1", true, 0), seat("2", false, 5)));
        games.save(game("left-lost", 4, "2", seat("1", true, 6), seat("2", false, 0), bot("bot-1")));

        PlayerStats result = stats.statsFor("1");

        assertThat(result.name()).isEqualTo("player 1");
        assertThat(result.gamesPlayed()).isEqualTo(4);
        assertThat(result.wins()).isEqualTo(1);
        assertThat(result.abandoned()).isEqualTo(2);
        assertThat(result.winRate()).isEqualTo(0.25);
        assertThat(result.recentGames()).containsExactly(
                new PlayerStats.RecentGame("left-lost", START.plusSeconds(4), false, true, 6,
                        List.of("player 2", "Bot")),
                new PlayerStats.RecentGame("left-bot-won", START.plusSeconds(3), false, true, 0, List.of("player 2")),
                new PlayerStats.RecentGame("lost", START.plusSeconds(2), false, false, 2, List.of("player 2")),
                new PlayerStats.RecentGame("won", START.plusSeconds(1), true, false, 0, List.of("player 2")));
    }

    @Test
    void onlyTheTenNewestGamesAreListed() {
        for (int i = 1; i <= 12; i++) {
            games.save(game("g" + i, i, "2", new GameRecord.Player("1", "name " + i, false, false, 1),
                    seat("2", false, 0)));
        }

        PlayerStats result = stats.statsFor("1");

        assertThat(result.gamesPlayed()).isEqualTo(12);
        assertThat(result.name()).isEqualTo("name 12");
        assertThat(result.recentGames()).extracting(PlayerStats.RecentGame::gameId)
                .containsExactly("g12", "g11", "g10", "g9", "g8", "g7", "g6", "g5", "g4", "g3");
    }

    private static GameRecord game(String id, int second, String winner, GameRecord.Player... players) {
        return new GameRecord(id, START.plusSeconds(second), winner, List.of(players));
    }

    private static GameRecord.Player seat(String playerId, boolean abandoned, int cardsLeft) {
        return new GameRecord.Player(playerId, "player " + playerId, false, abandoned, cardsLeft);
    }

    private static GameRecord.Player bot(String playerId) {
        return new GameRecord.Player(playerId, "Bot", true, false, 3);
    }
}
