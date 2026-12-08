package com.macao.lobbyservice.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.lobbyservice.domain.Room;
import com.macao.lobbyservice.domain.Seat;
import com.macao.lobbyservice.exceptions.ConcurrentUpdateException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

@Testcontainers
class RedisRoomRepositoryTest {

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
            .withExposedPorts(6379);

    private static StringRedisTemplate redis;
    private static RedisRoomRepository repository;

    private static final Seat ANA = Seat.human("1", "ana");
    private static final Seat BOB = Seat.human("2", "bob");

    @BeforeAll
    static void connect() {
        LettuceConnectionFactory factory = new LettuceConnectionFactory(
                new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(6379)));
        factory.afterPropertiesSet();
        factory.start();
        redis = new StringRedisTemplate(factory);
        repository = new RedisRoomRepository(redis, JsonMapper.builder().build(), Duration.ofMinutes(30));
    }

    @BeforeEach
    void emptyRedis() {
        redis.execute(connection -> {
            connection.serverCommands().flushAll();
            return null;
        }, true);
    }

    @Test
    void savesAndReadsTheRoomBack() {
        Room room = Room.create("r1", "Masa lui Ana", 4, ANA).join(BOB).addBot("1");

        Room saved = repository.save(room);

        assertThat(saved.version()).isEqualTo(1);
        assertThat(repository.findById("r1")).contains(saved);
    }

    @Test
    void rejectsSavingAStaleVersion() {
        Room room = Room.create("r1", "Masa lui Ana", 4, ANA);
        Room saved = repository.save(room);

        assertThatThrownBy(() -> repository.save(room.join(BOB))).isInstanceOf(ConcurrentUpdateException.class);
        assertThat(repository.findById("r1")).contains(saved);
    }

    @Test
    void onlyOneOfManyConcurrentSavesWins() throws Exception {
        Room read = repository.save(Room.create("r1", "Masa lui Ana", 6, ANA));
        List<Callable<Boolean>> joins = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Seat player = Seat.human("p" + i, "player " + i);
            joins.add(() -> {
                try {
                    repository.save(read.join(player));
                    return true;
                } catch (ConcurrentUpdateException e) {
                    return false;
                }
            });
        }

        int wins = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            for (Future<Boolean> result : pool.invokeAll(joins)) {
                wins += result.get() ? 1 : 0;
            }
        }

        assertThat(wins).isEqualTo(1);
        assertThat(repository.findById("r1").orElseThrow().seats()).hasSize(2);
    }

    @Test
    void rejectsDeletingAStaleVersion() {
        Room stale = repository.save(Room.create("r1", "Masa lui Ana", 4, ANA));
        repository.save(stale.join(BOB));

        assertThatThrownBy(() -> repository.delete(stale)).isInstanceOf(ConcurrentUpdateException.class);
        assertThat(repository.findById("r1")).isPresent();
    }

    @Test
    void deletingRemovesTheRoomFromTheList() {
        Room saved = repository.save(Room.create("r1", "Masa lui Ana", 4, ANA));

        repository.delete(saved);

        assertThat(repository.findById("r1")).isEmpty();
        assertThat(repository.findWaiting()).isEmpty();
    }

    @Test
    void listsOnlyWaitingRooms() {
        Room waiting = repository.save(Room.create("r1", "Masa lui Ana", 4, ANA));
        Room toStart = repository.save(Room.create("r2", "Masa lui Bob", 4, BOB).addBot("2"));

        repository.save(toStart.started("game-1"));

        assertThat(repository.findWaiting()).containsExactly(waiting);
    }

    @Test
    void forgetsRoomsThatExpired() {
        repository.save(Room.create("r1", "Masa lui Ana", 4, ANA));

        redis.delete("lobby:room:r1");

        assertThat(repository.findWaiting()).isEmpty();
        assertThat(redis.opsForSet().members("lobby:rooms:waiting")).isEmpty();
    }

    @Test
    void roomsExpireAfterInactivity() {
        repository.save(Room.create("r1", "Masa lui Ana", 4, ANA));

        assertThat(redis.getExpire("lobby:room:r1")).isBetween(1L, Duration.ofMinutes(30).toSeconds());
    }

    @Test
    void aPlayerCanBeClaimedOnlyOnce() {
        assertThat(repository.claimPlayer("1", "r1")).isTrue();
        assertThat(repository.claimPlayer("1", "r2")).isFalse();
        assertThat(repository.findRoomIdOfPlayer("1")).contains("r1");

        repository.releasePlayer("1");

        assertThat(repository.findRoomIdOfPlayer("1")).isEmpty();
        assertThat(repository.claimPlayer("1", "r2")).isTrue();
    }
}
