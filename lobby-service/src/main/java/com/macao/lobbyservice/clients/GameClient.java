package com.macao.lobbyservice.clients;

import com.macao.lobbyservice.domain.Seat;
import java.util.List;

public interface GameClient {

    String createGame(List<Seat> seats);
}
