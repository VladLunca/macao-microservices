package com.macao.lobbyservice.domain;

public record Seat(String playerId, String name, boolean bot) {

    public static Seat human(String playerId, String name) {
        return new Seat(playerId, name, false);
    }

    public static Seat bot(int number) {
        return new Seat("bot-" + number, "Bot " + number, true);
    }
}
