package com.macao.gameservice.registry;

import com.macao.gameservice.domain.GameSession;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class InMemoryGameRegistry implements GameRegistry {

    private final Map<String, GameSession> games = new ConcurrentHashMap<>();

    @Override
    public void save(GameSession session) {
        games.put(session.gameId(), session);
    }

    @Override
    public Optional<GameSession> findById(String gameId) {
        return Optional.ofNullable(games.get(gameId));
    }

    @Override
    public void remove(String gameId) {
        games.remove(gameId);
    }
}
