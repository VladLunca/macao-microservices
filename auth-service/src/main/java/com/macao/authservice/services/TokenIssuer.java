package com.macao.authservice.services;

import com.macao.authservice.entities.User;

public interface TokenIssuer {

    IssuedToken issue(User user);

    record IssuedToken(String value, long expiresInSeconds) {
    }
}
