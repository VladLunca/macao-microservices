package com.macao.playerstatsservice.controllers;

import com.macao.playerstatsservice.dto.PlayerStats;
import com.macao.playerstatsservice.services.StatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/players")
public class StatsController {

    public static final String USER_ID = "X-User-Id";

    private final StatsService stats;

    public StatsController(StatsService stats) {
        this.stats = stats;
    }

    @GetMapping("/me/stats")
    public PlayerStats mine(@RequestHeader(USER_ID) String userId) {
        return stats.statsFor(userId);
    }

    @GetMapping("/{playerId}/stats")
    public PlayerStats of(@PathVariable String playerId) {
        return stats.statsFor(playerId);
    }
}
