package com.macao.gameservice.events;

import static org.assertj.core.api.Assertions.assertThat;

import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.domain.Player;
import com.macao.gameservice.registry.GameRegistry;
import com.macao.gameservice.services.GameService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"eureka.client.enabled=false", "game.bot-delay=0ms", "game.finished-retention=300ms"})
@Testcontainers
class GameEndedTest {

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void redis(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired
    private GameService gameService;

    @Autowired
    private GameRegistry registry;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void aFinishedGameIsPublishedOnceAndThenForgotten() throws InterruptedException {
        GameSession game = gameService.create(List.of(
                new Player("1", "ana", false), new Player("bot-1", "Bot 1", true)));
        gameService.takeOver(game.gameId(), "1");

        List<MapRecord<String, Object, Object>> records = List.of();
        for (int i = 0; i < 500 && (records.isEmpty() || registry.findById(game.gameId()).isPresent()); i++) {
            Thread.sleep(20);
            records = redis.opsForStream().range(RedisGameEventPublisher.STREAM, Range.unbounded());
        }

        assertThat(records).hasSize(1);
        assertThat(records.getFirst().getValue()).containsEntry("gameId", game.gameId());
        JsonNode event = jsonMapper.readTree((String) records.getFirst().getValue().get("payload"));
        assertThat(event.get("winner").asString()).isEqualTo(game.winner().orElseThrow());
        assertThat(event.at("/players/0/name").asString()).isEqualTo("ana");
        assertThat(event.at("/players/0/abandoned").asBoolean()).isTrue();
        assertThat(event.at("/players/1/abandoned").asBoolean()).isFalse();
        assertThat(event.get("turns")).hasSize(game.turnCount());
        assertThat(event.get("shuffles")).isNotEmpty();
        assertThat(registry.findById(game.gameId())).isEmpty();
    }
}
