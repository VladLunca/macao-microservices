package com.macao.gameservice.bots;

public interface BotTurnScheduler {

    void schedule(Runnable turn);
}
