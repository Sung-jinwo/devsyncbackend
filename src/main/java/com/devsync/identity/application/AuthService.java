package com.devsync.identity.application;

import java.util.Locale;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devsync.identity.domain.Role;
import com.devsync.identity.domain.UserEntity;
import com.devsync.identity.persistence.UserRepository;
import com.devsync.shared.exception.ApiException;
import com.devsync.shared.exception.ErrorCode;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;

    AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
    }

    @Transactional
    public UserView register(String email, String password, String displayName) {
        String normalizedEmail = normalize(email);
        if (users.existsByEmail(normalizedEmail)) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        UserEntity user = new UserEntity(
                normalizedEmail,
                passwordEncoder.encode(password),
                displayName.strip());
        return UserView.from(users.save(user));
    }

    @Transactional(readOnly = true)
    public LoginResult login(String email, String password) {
        UserEntity user = users.findByEmail(normalize(email))
                .filter(UserEntity::active)
                .orElseThrow(this::invalidCredentials);
        if (!passwordEncoder.matches(password, user.passwordHash())) {
            throw invalidCredentials();
        }
        return new LoginResult(UserView.from(user), tokens.issue(user));
    }

    @Transactional(readOnly = true)
    public UserView current(UUID userId) {
        return users.findById(userId)
                .filter(UserEntity::active)
                .map(UserView::from)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_UNAVAILABLE));
    }

    private String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private ApiException invalidCredentials() {
        return new ApiException(ErrorCode.INVALID_CREDENTIALS);
    }

    public record LoginResult(UserView user, TokenService.Token token) {
    }

    public record UserView(UUID id, String email, String displayName, Role role) {
        static UserView from(UserEntity user) {
            return new UserView(user.id(), user.email(), user.displayName(), user.role());
        }
    }
}
