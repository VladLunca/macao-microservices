package com.macao.playerstatsservice.controllers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.macao.playerstatsservice.IntegrationTest;
import com.macao.playerstatsservice.documents.GameRecord;
import com.macao.playerstatsservice.repositories.GameRecordRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class StatsControllerTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private GameRecordRepository games;

    @BeforeEach
    void oneFinishedGame() {
        games.deleteAll();
        games.save(new GameRecord("g1", Instant.parse("2026-12-15T10:00:00Z"), "1", List.of(
                new GameRecord.Player("1", "ana", false, false, 0),
                new GameRecord.Player("2", "bob", false, false, 4))));
    }

    @Test
    void myStatsComeFromTheUserHeader() throws Exception {
        mvc.perform(get("/api/players/me/stats").header(StatsController.USER_ID, "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerId").value("1"))
                .andExpect(jsonPath("$.name").value("ana"))
                .andExpect(jsonPath("$.gamesPlayed").value(1))
                .andExpect(jsonPath("$.wins").value(1))
                .andExpect(jsonPath("$.winRate").value(1.0))
                .andExpect(jsonPath("$.recentGames[0].won").value(true))
                .andExpect(jsonPath("$.recentGames[0].opponents[0]").value("bob"));
    }

    @Test
    void myStatsNeedTheUserHeader() throws Exception {
        mvc.perform(get("/api/players/me/stats")).andExpect(status().isBadRequest());
    }

    @Test
    void anyPlayerCanBeLookedUp() throws Exception {
        mvc.perform(get("/api/players/2/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerId").value("2"))
                .andExpect(jsonPath("$.wins").value(0))
                .andExpect(jsonPath("$.recentGames[0].cardsLeft").value(4))
                .andExpect(jsonPath("$.recentGames[0].endedAt").value("2026-12-15T10:00:00Z"));
    }
}
