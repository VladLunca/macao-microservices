package com.macao.gameservice.registry;

import com.macao.gameservice.domain.GameSession;
import java.util.Optional;

public interface GameRegistry {

    void save(GameSession session);

    Optional<GameSession> findById(String gameId);

    void remove(String gameId);
}
