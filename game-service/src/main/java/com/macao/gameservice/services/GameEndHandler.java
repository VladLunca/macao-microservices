package com.macao.gameservice.services;

import com.macao.gameservice.domain.GameSession;

public interface GameEndHandler {

    void gameEnded(GameSession session);
}
