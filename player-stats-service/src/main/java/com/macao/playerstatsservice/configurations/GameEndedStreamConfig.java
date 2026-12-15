package com.macao.playerstatsservice.configurations;

import static com.macao.playerstatsservice.events.GameEndedListener.GROUP;
import static com.macao.playerstatsservice.events.GameEndedListener.STREAM;

import com.macao.playerstatsservice.events.GameEndedListener;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;
import org.springframework.data.redis.stream.StreamMessageListenerContainer.StreamMessageListenerContainerOptions;
import org.springframework.data.redis.stream.StreamMessageListenerContainer.StreamReadRequest;

@Configuration
public class GameEndedStreamConfig {

    private static final Logger log = LoggerFactory.getLogger(GameEndedStreamConfig.class);

    @Bean(destroyMethod = "stop")
    StreamMessageListenerContainer<String, MapRecord<String, String, String>> gameEndedContainer(
            RedisConnectionFactory connectionFactory, StringRedisTemplate redis, GameEndedListener listener,
            @Value("${stats.consumer-name}") String consumerName) {
        createGroup(redis);
        Consumer consumer = Consumer.from(GROUP, consumerName);
        retryPending(redis, consumer, listener);

        var options = StreamMessageListenerContainerOptions.builder().pollTimeout(Duration.ofSeconds(1)).build();
        var container = StreamMessageListenerContainer.create(connectionFactory, options);
        container.register(StreamReadRequest.builder(StreamOffset.create(STREAM, ReadOffset.lastConsumed()))
                .consumer(consumer)
                .autoAcknowledge(false)
                .cancelOnError(e -> false)
                .errorHandler(e -> {
                    if (container.isRunning()) {
                        log.error("Could not handle a game-ended entry", e);
                    }
                })
                .build(), listener);
        container.start();
        return container;
    }

    private void createGroup(StringRedisTemplate redis) {
        try {
            redis.opsForStream().createGroup(STREAM, ReadOffset.from("0"), GROUP);
        } catch (DataAccessException e) {
            String cause = NestedExceptionUtils.getMostSpecificCause(e).getMessage();
            if (cause == null || !cause.contains("BUSYGROUP")) {
                throw e;
            }
        }
    }

    private void retryPending(StringRedisTemplate redis, Consumer consumer, GameEndedListener listener) {
        try {
            List<MapRecord<String, String, String>> pending;
            while (!(pending = redis.<String, String>opsForStream().read(consumer,
                    StreamReadOptions.empty().count(100), StreamOffset.create(STREAM, ReadOffset.from("0")))).isEmpty()) {
                pending.forEach(listener::onMessage);
            }
        } catch (RuntimeException e) {
            log.error("Could not retry pending game-ended entries, they stay pending until the next start", e);
        }
    }
}
