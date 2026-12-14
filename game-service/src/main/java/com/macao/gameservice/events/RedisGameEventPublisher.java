package com.macao.gameservice.events;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.RedisStreamCommands.XAddOptions;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RedisGameEventPublisher implements GameEventPublisher {

    public static final String STREAM = "game-ended";
    private static final long MAX_LENGTH = 10_000;
    private static final Logger log = LoggerFactory.getLogger(RedisGameEventPublisher.class);

    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;

    public RedisGameEventPublisher(StringRedisTemplate redis, JsonMapper jsonMapper) {
        this.redis = redis;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void gameEnded(GameEnded event) {
        Map<String, String> fields = Map.of(
                "gameId", event.gameId(),
                "payload", jsonMapper.writeValueAsString(event));
        try {
            redis.opsForStream().add(StreamRecords.mapBacked(fields).withStreamKey(STREAM),
                    XAddOptions.maxlen(MAX_LENGTH).approximateTrimming(true));
        } catch (DataAccessException e) {
            log.error("Could not publish the end of game {}", event.gameId(), e);
        }
    }
}
