package com.macao.authservice.exceptions;

/** Same message whether the user is unknown or the password is wrong, so neither can be told apart. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid login or password");
    }
}
