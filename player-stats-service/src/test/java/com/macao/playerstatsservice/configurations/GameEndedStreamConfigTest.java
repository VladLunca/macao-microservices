package com.macao.playerstatsservice.configurations;

import static com.macao.playerstatsservice.events.GameEndedListener.GROUP;
import static com.macao.playerstatsservice.events.GameEndedListener.STREAM;
import static org.assertj.core.api.Assertions.assertThat;

import com.macao.playerstatsservice.IntegrationTest;
import com.macao.playerstatsservice.events.GameEndedListener;
import com.macao.playerstatsservice.repositories.GameRecordRepository;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;
import org.springframework.test.annotation.DirtiesContext;

@DirtiesContext
class GameEndedStreamConfigTest extends IntegrationTest {

    private static final String CONSUMER = "player-stats-1";

    @Autowired
    private StreamMessageListenerContainer<String, MapRecord<String, String, String>> gameEndedContainer;

    @Autowired
    private RedisConnectionFactory connectionFactory;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private GameEndedListener listener;

    @Autowired
    private GameRecordRepository games;

    @Test
    void anEntryLeftPendingIsStoredOnTheNextStart() throws InterruptedException {
        gameEndedContainer.stop();
        Thread.sleep(1500);
        redis.opsForStream().add(StreamRecords.mapBacked(Map.of("gameId", "crashed",
                "payload", """
                        {"gameId":"crashed","endedAt":"2026-12-15T10:00:00Z","winner":"1",
                         "players":[{"playerId":"1","name":"ana","bot":false,"abandoned":false,"cardsLeft":0}]}"""))
                .withStreamKey(STREAM));
        redis.opsForStream().read(Consumer.from(GROUP, CONSUMER), StreamOffset.create(STREAM, ReadOffset.lastConsumed()));
        assertThat(games.existsById("crashed")).isFalse();
        assertThat(pending()).isEqualTo(1);

        new GameEndedStreamConfig().gameEndedContainer(connectionFactory, redis, listener, CONSUMER).stop();

        assertThat(games.existsById("crashed")).isTrue();
        assertThat(pending()).isZero();
    }

    private long pending() {
        return redis.opsForStream().pending(STREAM, GROUP).getTotalPendingMessages();
    }
}
