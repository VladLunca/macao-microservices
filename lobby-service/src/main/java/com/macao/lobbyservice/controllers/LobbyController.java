package com.macao.lobbyservice.controllers;

import com.macao.lobbyservice.domain.Seat;
import com.macao.lobbyservice.dto.CreateRoomRequest;
import com.macao.lobbyservice.dto.RoomResponse;
import com.macao.lobbyservice.services.LobbyService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/lobby/rooms")
public class LobbyController {

    public static final String USER_ID = "X-User-Id";
    public static final String USERNAME = "X-Username";

    private final LobbyService lobby;

    public LobbyController(LobbyService lobby) {
        this.lobby = lobby;
    }

    @GetMapping
    public List<RoomResponse> list() {
        return lobby.listWaiting().stream().map(RoomResponse::from).toList();
    }

    @GetMapping("/{roomId}")
    public RoomResponse get(@PathVariable String roomId) {
        return RoomResponse.from(lobby.get(roomId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RoomResponse create(@RequestHeader(USER_ID) String userId, @RequestHeader(USERNAME) String username,
                               @Valid @RequestBody CreateRoomRequest request) {
        return RoomResponse.from(lobby.create(Seat.human(userId, username), request.name(), request.maxPlayers()));
    }

    @PostMapping("/{roomId}/join")
    public RoomResponse join(@PathVariable String roomId,
                             @RequestHeader(USER_ID) String userId, @RequestHeader(USERNAME) String username) {
        return RoomResponse.from(lobby.join(roomId, Seat.human(userId, username)));
    }

    @PostMapping("/{roomId}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable String roomId, @RequestHeader(USER_ID) String userId) {
        lobby.leave(roomId, userId);
    }

    @PostMapping("/{roomId}/bots")
    public RoomResponse addBot(@PathVariable String roomId, @RequestHeader(USER_ID) String userId) {
        return RoomResponse.from(lobby.addBot(roomId, userId));
    }

    @DeleteMapping("/{roomId}/bots/{botId}")
    public RoomResponse removeBot(@PathVariable String roomId, @PathVariable String botId,
                                  @RequestHeader(USER_ID) String userId) {
        return RoomResponse.from(lobby.removeBot(roomId, userId, botId));
    }

    @PostMapping("/{roomId}/start")
    public RoomResponse start(@PathVariable String roomId, @RequestHeader(USER_ID) String userId) {
        return RoomResponse.from(lobby.start(roomId, userId));
    }
}
