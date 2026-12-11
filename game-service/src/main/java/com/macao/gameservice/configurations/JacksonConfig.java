package com.macao.gameservice.configurations;

import com.macao.engine.move.Move;
import com.macao.gameservice.json.MoveMixin;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JacksonConfig {

    @Bean
    JsonMapperBuilderCustomizer moveFormat() {
        return builder -> builder.addMixIn(Move.class, MoveMixin.class);
    }
}
