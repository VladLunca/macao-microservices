package com.macao.gameservice.controllers;

import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.dto.CreatedGame;
import com.macao.gameservice.dto.SeatRequest;
import com.macao.gameservice.services.DisconnectTimeouts;
import com.macao.gameservice.services.GameService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/games")
public class InternalGameController {

    private final GameService gameService;
    private final DisconnectTimeouts timeouts;

    public InternalGameController(GameService gameService, DisconnectTimeouts timeouts) {
        this.gameService = gameService;
        this.timeouts = timeouts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedGame create(@RequestBody List<@Valid SeatRequest> seats) {
        GameSession session = gameService.create(seats.stream().map(SeatRequest::toPlayer).toList());
        timeouts.awaitPlayers(session);
        return new CreatedGame(session.gameId());
    }
}
