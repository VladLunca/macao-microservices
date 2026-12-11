package com.macao.gameservice.services;

import com.macao.engine.card.Shuffler;
import com.macao.engine.move.Move;
import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.domain.Player;
import com.macao.gameservice.exceptions.NotFoundException;
import com.macao.gameservice.exceptions.NotInGameException;
import com.macao.gameservice.notifications.GameNotifier;
import com.macao.gameservice.registry.GameRegistry;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class GameService {

    private final GameRegistry registry;
    private final Shuffler shuffler;
    private final GameNotifier notifier;

    public GameService(GameRegistry registry, Shuffler shuffler, GameNotifier notifier) {
        this.registry = registry;
        this.shuffler = shuffler;
        this.notifier = notifier;
    }

    public GameSession create(List<Player> players) {
        GameSession session = GameSession.start(UUID.randomUUID().toString(), players, shuffler);
        registry.save(session);
        return session;
    }

    public GameSession get(String gameId) {
        return registry.findById(gameId)
                .orElseThrow(() -> new NotFoundException("Game " + gameId + " not found"));
    }

    public void move(String gameId, String playerId, Move move) {
        GameSession session = get(gameId);
        if (!session.hasPlayer(playerId)) {
            throw new NotInGameException("Player " + playerId + " is not in game " + gameId);
        }
        synchronized (session) {
            session.apply(playerId, move);
            notifier.stateChanged(session);
        }
    }
}
