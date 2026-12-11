package com.macao.gameservice.configurations;

import com.macao.engine.card.RandomShuffler;
import com.macao.engine.card.Shuffler;
import java.security.SecureRandom;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ShufflerConfig {

    @Bean
    Shuffler shuffler() {
        return new RandomShuffler(new SecureRandom());
    }
}
