package com.macao.lobbyservice.exceptions;

public class NotHostException extends RuntimeException {

    public NotHostException() {
        super("Only the host can do this");
    }
}
