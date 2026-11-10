package com.macao.authservice.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.macao.authservice.dto.AuthResponse;
import com.macao.authservice.dto.LoginRequest;
import com.macao.authservice.dto.RegisterRequest;
import com.macao.authservice.entities.User;
import com.macao.authservice.exceptions.InvalidCredentialsException;
import com.macao.authservice.exceptions.UserAlreadyExistsException;
import com.macao.authservice.repositories.UserRepository;
import com.macao.authservice.services.TokenIssuer.IssuedToken;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * AuthService alone: no Spring, no database, no JWT. Every dependency is an interface,
 * so each one is replaced by a mock or a tiny fake.
 */
class AuthServiceTest {

    private static final String TOKEN = "token-for-ana";

    private final UserRepository users = mock(UserRepository.class);
    private final TokenIssuer tokens = mock(TokenIssuer.class);
    private final CountingPasswordEncoder passwordEncoder = new CountingPasswordEncoder();

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(users, tokens, passwordEncoder);
        passwordEncoder.matchesCalls = 0;
        when(tokens.issue(any())).thenReturn(new IssuedToken(TOKEN, 900));
    }

    @Test
    void registerStoresTheHashNotThePassword() {
        when(users.saveAndFlush(any())).thenAnswer(call -> withId(call.getArgument(0), 7L));

        AuthResponse response = authService.register(new RegisterRequest("ana", "ana@test.ro", "parola123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed:parola123");
        assertThat(response.accessToken()).isEqualTo(TOKEN);
        assertThat(response.expiresIn()).isEqualTo(900);
        assertThat(response.user().id()).isEqualTo(7L);
        assertThat(response.user().username()).isEqualTo("ana");
    }

    @Test
    void registerRejectsTakenUsernameWithoutSaving() {
        when(users.existsByUsername("ana")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("ana", "ana@test.ro", "parola123")))
                .isInstanceOf(UserAlreadyExistsException.class)
                .hasMessage("Username is already taken");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void registerRejectsTakenEmailWithoutSaving() {
        when(users.existsByEmail("ana@test.ro")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("ana", "ana@test.ro", "parola123")))
                .isInstanceOf(UserAlreadyExistsException.class)
                .hasMessage("Email is already registered");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void registerTurnsAUniqueKeyRaceIntoAConflict() {
        when(users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> authService.register(new RegisterRequest("ana", "ana@test.ro", "parola123")))
                .isInstanceOf(UserAlreadyExistsException.class);
    }

    @Test
    void loginWithEmailLooksUpByEmail() {
        when(users.findByEmail("ana@test.ro")).thenReturn(Optional.of(storedAna()));

        AuthResponse response = authService.login(new LoginRequest("ana@test.ro", "parola123"));

        assertThat(response.user().username()).isEqualTo("ana");
        verify(users, never()).findByUsername(any());
    }

    @Test
    void loginWithUsernameLooksUpByUsername() {
        when(users.findByUsername("ana")).thenReturn(Optional.of(storedAna()));

        AuthResponse response = authService.login(new LoginRequest("ana", "parola123"));

        assertThat(response.accessToken()).isEqualTo(TOKEN);
        verify(users, never()).findByEmail(any());
    }

    @Test
    void loginRejectsAWrongPassword() {
        when(users.findByUsername("ana")).thenReturn(Optional.of(storedAna()));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana", "wrong-password")))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(tokens, never()).issue(any());
    }

    @Test
    void loginChecksAPasswordEvenForAnUnknownUser() {
        when(users.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody", "parola123")))
                .isInstanceOf(InvalidCredentialsException.class);
        // Same work as for a real user, so response time does not reveal which usernames exist
        assertThat(passwordEncoder.matchesCalls).isEqualTo(1);
    }

    private static User storedAna() {
        return withId(new User("ana", "ana@test.ro", "hashed:parola123"), 7L);
    }

    /** The id is normally set by the database. */
    private static User withId(User user, long id) {
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    /** Readable "hashes" and a call counter: no BCrypt cost, and the test can see what was checked. */
    private static final class CountingPasswordEncoder implements PasswordEncoder {

        int matchesCalls;

        @Override
        public String encode(CharSequence rawPassword) {
            return "hashed:" + rawPassword;
        }

        @Override
        public boolean matches(CharSequence rawPassword, String encodedPassword) {
            matchesCalls++;
            return encode(rawPassword).equals(encodedPassword);
        }
    }
}
