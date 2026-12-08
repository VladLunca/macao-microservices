package com.macao.lobbyservice.exceptions;

public class ConcurrentUpdateException extends RuntimeException {

    public ConcurrentUpdateException(String roomId) {
        super("Room " + roomId + " was changed by another request");
    }
}
