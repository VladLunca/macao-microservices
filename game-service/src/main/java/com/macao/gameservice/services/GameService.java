package com.macao.gameservice.services;

import com.macao.engine.bot.BotStrategy;
import com.macao.engine.card.Shuffler;
import com.macao.engine.move.Move;
import com.macao.gameservice.bots.BotTurnScheduler;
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
    private final BotStrategy bot;
    private final BotTurnScheduler botTurns;
    private final GameEndHandler endHandler;

    public GameService(GameRegistry registry, Shuffler shuffler, GameNotifier notifier,
                       BotStrategy bot, BotTurnScheduler botTurns, GameEndHandler endHandler) {
        this.registry = registry;
        this.shuffler = shuffler;
        this.notifier = notifier;
        this.bot = bot;
        this.botTurns = botTurns;
        this.endHandler = endHandler;
    }

    public GameSession create(List<Player> players) {
        GameSession session = GameSession.start(UUID.randomUUID().toString(), players, shuffler);
        registry.save(session);
        synchronized (session) {
            changed(session);
        }
        return session;
    }

    public GameSession get(String gameId) {
        return registry.findById(gameId)
                .orElseThrow(() -> new NotFoundException("Game " + gameId + " not found"));
    }

    public void move(String gameId, String playerId, Move move) {
        GameSession session = getWithPlayer(gameId, playerId);
        synchronized (session) {
            session.apply(playerId, move);
            changed(session);
        }
    }

    public void takeOver(String gameId, String playerId) {
        GameSession session = getWithPlayer(gameId, playerId);
        synchronized (session) {
            if (!session.isFinished()) {
                session.takeOver(playerId);
                changed(session);
            }
        }
    }

    public void giveBack(String gameId, String playerId) {
        GameSession session = getWithPlayer(gameId, playerId);
        synchronized (session) {
            boolean wasBotControlled = session.isBotControlled(playerId);
            session.giveBack(playerId);
            if (wasBotControlled) {
                notifier.stateChanged(session);
            }
        }
    }

    void playBot(String gameId, int expectedTurn) {
        GameSession session = registry.findById(gameId).orElse(null);
        if (session == null) {
            return;
        }
        synchronized (session) {
            if (session.isFinished() || session.turnCount() != expectedTurn) {
                return;
            }
            String player = session.currentPlayer();
            if (!session.isBotControlled(player)) {
                return;
            }
            session.apply(player, bot.choose(session.viewFor(player), session.legalMoves(player)));
            changed(session);
        }
    }

    private void changed(GameSession session) {
        notifier.stateChanged(session);
        if (session.isFinished()) {
            endHandler.gameEnded(session);
        } else if (session.isBotControlled(session.currentPlayer())) {
            String gameId = session.gameId();
            int turn = session.turnCount();
            botTurns.schedule(() -> playBot(gameId, turn));
        }
    }

    private GameSession getWithPlayer(String gameId, String playerId) {
        GameSession session = get(gameId);
        if (!session.hasPlayer(playerId)) {
            throw new NotInGameException("Player " + playerId + " is not in game " + gameId);
        }
        return session;
    }
}
