package com.macao.authservice.services;

import com.macao.authservice.dto.AuthResponse;
import com.macao.authservice.dto.LoginRequest;
import com.macao.authservice.dto.RegisterRequest;
import com.macao.authservice.entities.User;
import com.macao.authservice.exceptions.InvalidCredentialsException;
import com.macao.authservice.exceptions.UserAlreadyExistsException;
import com.macao.authservice.repositories.UserRepository;
import com.macao.authservice.services.TokenIssuer.IssuedToken;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final TokenIssuer tokens;
    private final PasswordEncoder passwordEncoder;

    // Checked when the user does not exist, so both failures take the same time
    private final String dummyHash;

    public AuthService(UserRepository users, TokenIssuer tokens, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode("dummy-password");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new UserAlreadyExistsException("Username is already taken");
        }
        if (users.existsByEmail(request.email())) {
            throw new UserAlreadyExistsException("Email is already registered");
        }
        User user;
        try {
            user = users.saveAndFlush(new User(
                    request.username(), request.email(), passwordEncoder.encode(request.password())));
        } catch (DataIntegrityViolationException e) {
            // Two registrations with the same name at the same moment: the unique key decides
            throw new UserAlreadyExistsException("Username or email is already taken");
        }
        return response(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        // Usernames cannot contain '@', so this tells the two apart
        Optional<User> user = request.login().contains("@")
                ? users.findByEmail(request.login())
                : users.findByUsername(request.login());

        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (user.isEmpty() || !matches) {
            throw new InvalidCredentialsException();
        }
        return response(user.get());
    }

    private AuthResponse response(User user) {
        IssuedToken token = tokens.issue(user);
        return AuthResponse.bearer(token.value(), token.expiresInSeconds(), user.getId(), user.getUsername());
    }
}
