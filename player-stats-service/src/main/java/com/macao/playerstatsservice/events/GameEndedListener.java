package com.macao.playerstatsservice.events;

import com.macao.playerstatsservice.documents.GameRecord;
import com.macao.playerstatsservice.repositories.GameRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class GameEndedListener implements StreamListener<String, MapRecord<String, String, String>> {

    public static final String STREAM = "game-ended";
    public static final String GROUP = "player-stats";
    private static final Logger log = LoggerFactory.getLogger(GameEndedListener.class);

    private final GameRecordRepository games;
    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;

    public GameEndedListener(GameRecordRepository games, StringRedisTemplate redis, JsonMapper jsonMapper) {
        this.games = games;
        this.redis = redis;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void onMessage(MapRecord<String, String, String> message) {
        GameRecord game = read(message);
        if (game != null) {
            games.save(game);
        }
        redis.opsForStream().acknowledge(GROUP, message);
    }

    private GameRecord read(MapRecord<String, String, String> message) {
        String payload = message.getValue().get("payload");
        try {
            GameRecord game = payload == null ? null : jsonMapper.readValue(payload, GameRecord.class);
            if (game != null && game.gameId() != null) {
                return game;
            }
        } catch (JacksonException e) {
            log.error("Could not read game-ended entry {}", message.getId(), e);
            return null;
        }
        log.error("Skipping game-ended entry {} without a game", message.getId());
        return null;
    }
}
