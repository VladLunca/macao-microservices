package com.macao.gameservice.events;

import com.macao.engine.card.Card;
import com.macao.gameservice.domain.GameSession;
import java.time.Instant;
import java.util.List;

public record GameEnded(
        String gameId,
        Instant endedAt,
        String winner,
        List<Participant> players,
        List<List<Card>> shuffles,
        List<GameSession.Turn> turns) {

    public record Participant(String playerId, String name, boolean bot, boolean abandoned, int cardsLeft) {
    }

    public static GameEnded from(GameSession session, Instant endedAt) {
        List<Participant> participants = session.players().stream()
                .map(player -> new Participant(player.playerId(), player.name(), player.bot(),
                        !player.bot() && session.isBotControlled(player.playerId()),
                        session.viewFor(player.playerId()).hand().size()))
                .toList();
        return new GameEnded(session.gameId(), endedAt, session.winner().orElseThrow(), participants,
                session.shuffles(), session.turns());
    }
}
