package com.macao.gameservice.notifications;

import com.macao.gameservice.domain.GameSession;

public interface GameNotifier {

    void stateChanged(GameSession session);
}
