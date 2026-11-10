package com.macao.authservice.services;

import com.macao.authservice.entities.User;

/** Issues the access token a user gets after register or login. The format is up to the implementation. */
public interface TokenIssuer {

    IssuedToken issue(User user);

    record IssuedToken(String value, long expiresInSeconds) {
    }
}
