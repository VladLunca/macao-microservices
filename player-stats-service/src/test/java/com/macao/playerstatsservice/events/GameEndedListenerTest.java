package com.macao.playerstatsservice.events;

import static com.macao.playerstatsservice.events.GameEndedListener.GROUP;
import static com.macao.playerstatsservice.events.GameEndedListener.STREAM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.macao.playerstatsservice.IntegrationTest;
import com.macao.playerstatsservice.documents.GameRecord;
import com.macao.playerstatsservice.repositories.GameRecordRepository;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;

class GameEndedListenerTest extends IntegrationTest {

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private GameRecordRepository games;

    @BeforeEach
    void clean() {
        games.deleteAll();
    }

    @Test
    void aFinishedGameIsStoredAndAcknowledged() {
        publish(Map.of("gameId", "g1", "payload", event("g1")));

        await().untilAsserted(() -> assertThat(games.findById("g1")).hasValueSatisfying(game -> {
            assertThat(game.endedAt()).isEqualTo(Instant.parse("2026-12-15T10:00:00Z"));
            assertThat(game.winner()).isEqualTo("1");
            assertThat(game.players()).containsExactly(
                    new GameRecord.Player("1", "ana", false, false, 0),
                    new GameRecord.Player("2", "bob", false, true, 3));
        }));
        await().untilAsserted(() -> assertThat(pending()).isZero());
    }

    @Test
    void theSameGameTwiceIsStoredOnce() {
        publish(Map.of("gameId", "g1", "payload", event("g1")));
        publish(Map.of("gameId", "g1", "payload", event("g1")));
        publish(Map.of("gameId", "marker", "payload", event("marker")));

        await().until(() -> games.existsById("marker"));
        assertThat(games.count()).isEqualTo(2);
    }

    @Test
    void unreadableEntriesAreSkipped() {
        publish(Map.of("gameId", "broken", "payload", "not json"));
        publish(Map.of("gameId", "empty"));
        publish(Map.of("gameId", "g2", "payload", event("g2")));

        await().until(() -> games.existsById("g2"));
        await().untilAsserted(() -> assertThat(pending()).isZero());
        assertThat(games.count()).isEqualTo(1);
    }

    private void publish(Map<String, String> fields) {
        redis.opsForStream().add(StreamRecords.mapBacked(fields).withStreamKey(STREAM));
    }

    private long pending() {
        return redis.opsForStream().pending(STREAM, GROUP).getTotalPendingMessages();
    }

    static String event(String gameId) {
        return """
                {"gameId":"%s","endedAt":"2026-12-15T10:00:00Z","winner":"1",
                 "players":[{"playerId":"1","name":"ana","bot":false,"abandoned":false,"cardsLeft":0},
                            {"playerId":"2","name":"bob","bot":false,"abandoned":true,"cardsLeft":3}],
                 "shuffles":[[{"rank":"ACE","suit":"HEARTS"}]],
                 "turns":[{"playerId":"1","move":{"type":"DRAW"}}]}""".formatted(gameId);
    }
}
