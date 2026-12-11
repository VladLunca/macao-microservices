package com.macao.gameservice.configurations;

import com.macao.engine.bot.BotStrategy;
import com.macao.engine.bot.RandomBot;
import com.macao.gameservice.bots.BotTurnScheduler;
import com.macao.gameservice.bots.DelayedBotTurnScheduler;
import java.time.Duration;
import java.util.Random;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
public class BotConfig {

    @Bean
    BotStrategy botStrategy() {
        return new RandomBot(new Random());
    }

    @Bean
    ThreadPoolTaskScheduler botTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("bot-");
        return scheduler;
    }

    @Bean
    BotTurnScheduler botTurnScheduler(ThreadPoolTaskScheduler botTaskScheduler,
                                      @Value("${game.bot-delay:700ms}") Duration delay) {
        return new DelayedBotTurnScheduler(botTaskScheduler, delay);
    }
}
