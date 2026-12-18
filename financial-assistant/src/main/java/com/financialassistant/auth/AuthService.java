package com.financialassistant.auth;

import com.financialassistant.auth.AuthDtos.AuthResponse;
import com.financialassistant.auth.AuthDtos.LoginRequest;
import com.financialassistant.auth.AuthDtos.RegisterRequest;
import com.financialassistant.common.BusinessException;
import com.financialassistant.user.Role;
import com.financialassistant.user.User;
import com.financialassistant.user.UserDtos.UserRequest;
import com.financialassistant.user.UserDtos.UserResponse;
import com.financialassistant.user.UserRepository;
import com.financialassistant.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

/** Inregistrare, login si logout cu token (sesiune salvata in tabelul auth_tokens). */
@Service
@RequiredArgsConstructor
public class AuthService {
    /** O sesiune ramane valabila 7 zile. */
    static final int TOKEN_DAYS = 7;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserService userService;
    private final UserRepository users;
    private final AuthTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;

    /** Orice vizitator isi poate face cont; contul nou are mereu rolul USER. */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        UserResponse created = userService.create(new UserRequest(request.fullName(), request.email(),
                request.currency(), request.password(), Role.USER));
        return issueToken(userService.getEntity(created.id()));
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = users.findByEmailIgnoreCase(request.email().trim())
                .filter(u -> u.getPasswordHash() != null && passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Email sau parola gresita"));
        tokens.deleteExpired(LocalDateTime.now());
        return issueToken(user);
    }

    @Transactional
    public void logout(String token) {
        if (token != null) tokens.deleteByToken(token);
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return userService.get(userId);
    }

    /** Gaseste utilizatorul unui token valid sau null (token lipsa, gresit sau expirat). */
    @Transactional(readOnly = true)
    public CurrentUser resolve(String token) {
        if (token == null || token.isBlank()) return null;
        return tokens.findWithUser(token.trim())
                .filter(t -> t.getExpiresAt().isAfter(LocalDateTime.now()))
                .map(t -> new CurrentUser(t.getUser().getId(), t.getUser().getRole()))
                .orElse(null);
    }

    /** Scoate tokenul din headerul "Authorization: Bearer <token>". */
    public static String bearer(String header) {
        if (header == null) return null;
        String value = header.trim();
        return value.regionMatches(true, 0, "Bearer ", 0, 7) ? value.substring(7).trim() : null;
    }

    private AuthResponse issueToken(User user) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        AuthToken token = new AuthToken();
        token.setToken(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
        token.setUser(user);
        token.setExpiresAt(LocalDateTime.now().plusDays(TOKEN_DAYS));
        tokens.save(token);
        return new AuthResponse(token.getToken(), UserResponse.from(user));
    }
}
