package com.macao.lobbyservice.repositories;

import com.macao.lobbyservice.domain.Room;
import com.macao.lobbyservice.domain.RoomStatus;
import com.macao.lobbyservice.exceptions.ConcurrentUpdateException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class RedisRoomRepository implements RoomRepository {

    private static final String ROOM_KEY = "lobby:room:";
    private static final String WAITING_KEY = "lobby:rooms:waiting";
    private static final String PLAYER_KEY = "lobby:player:";

    private static final RedisScript<Long> SAVE =
            RedisScript.of(new ClassPathResource("scripts/save-room.lua"), Long.class);
    private static final RedisScript<Long> DELETE =
            RedisScript.of(new ClassPathResource("scripts/delete-room.lua"), Long.class);

    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final Duration ttl;

    public RedisRoomRepository(StringRedisTemplate redis, JsonMapper json,
                               @Value("${lobby.room-ttl}") Duration ttl) {
        this.redis = redis;
        this.json = json;
        this.ttl = ttl;
    }

    @Override
    public Optional<Room> findById(String roomId) {
        Object data = redis.opsForHash().get(ROOM_KEY + roomId, "data");
        return Optional.ofNullable(data).map(value -> json.readValue((String) value, Room.class));
    }

    @Override
    public List<Room> findWaiting() {
        Set<String> ids = redis.opsForSet().members(WAITING_KEY);
        List<Room> rooms = new ArrayList<>();
        for (String id : ids == null ? Set.<String>of() : ids) {
            findById(id).ifPresentOrElse(rooms::add, () -> redis.opsForSet().remove(WAITING_KEY, id));
        }
        return rooms;
    }

    @Override
    public Room save(Room room) {
        Room saved = room.withVersion(room.version() + 1);
        Long result = redis.execute(SAVE, List.of(ROOM_KEY + room.id(), WAITING_KEY),
                String.valueOf(room.version()),
                String.valueOf(saved.version()),
                json.writeValueAsString(saved),
                String.valueOf(ttl.toSeconds()),
                room.id(),
                room.status() == RoomStatus.WAITING ? "1" : "0");
        if (result == null || result != 1) {
            throw new ConcurrentUpdateException(room.id());
        }
        return saved;
    }

    @Override
    public void delete(Room room) {
        Long result = redis.execute(DELETE, List.of(ROOM_KEY + room.id(), WAITING_KEY),
                String.valueOf(room.version()), room.id());
        if (result == null || result != 1) {
            throw new ConcurrentUpdateException(room.id());
        }
    }

    @Override
    public boolean claimPlayer(String playerId, String roomId) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(PLAYER_KEY + playerId, roomId, ttl));
    }

    @Override
    public void releasePlayer(String playerId) {
        redis.delete(PLAYER_KEY + playerId);
    }

    @Override
    public Optional<String> findRoomIdOfPlayer(String playerId) {
        return Optional.ofNullable(redis.opsForValue().get(PLAYER_KEY + playerId));
    }
}
