package com.macao.playerstatsservice.documents;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("games")
@CompoundIndex(name = "player_recent", def = "{'players.playerId': 1, 'endedAt': -1}")
public record GameRecord(@Id String gameId, Instant endedAt, String winner, List<Player> players) {

    public record Player(String playerId, String name, boolean bot, boolean abandoned, int cardsLeft) {
    }
}
