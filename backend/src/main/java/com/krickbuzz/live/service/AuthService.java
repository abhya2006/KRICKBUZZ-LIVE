package com.krickbuzz.live.service;

import com.krickbuzz.live.auth.JwtTokenService;
import com.krickbuzz.live.dto.UserDto;
import com.krickbuzz.live.entity.Role;
import com.krickbuzz.live.entity.User;
import com.krickbuzz.live.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtTokenService tokens;
    private final String dummyPasswordHash;
    public AuthService(UserRepository users, PasswordEncoder passwords, JwtTokenService tokens) {
        this.users = users; this.passwords = passwords; this.tokens = tokens;
        this.dummyPasswordHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public AuthResponse signup(String emailInput, String password, String name) {
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must use at most 72 UTF-8 bytes.");
        String email = emailInput.trim().toLowerCase(Locale.ROOT);
        String displayName = name == null ? "" : name.trim();
        if (displayName.length() < 2 || displayName.length() > 100 || containsUnsafeText(displayName))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name must be 2–100 safe plain-text characters.");
        if (users.existsByEmailIgnoreCase(email)) throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        User user = new User();
        user.setEmail(email);
        user.setUsername(usernameFor(email));
        user.setDisplayName(displayName);
        user.setPasswordHash(passwords.encode(password));
        user.setRole(Role.FAN);
        try { users.saveAndFlush(user); }
        catch (DataIntegrityViolationException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists."); }
        return response(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(String emailInput, String password) {
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.");
        var user = users.findByEmailIgnoreCase(emailInput.trim()).orElse(null);
        boolean passwordMatches = passwords.matches(password, user == null ? dummyPasswordHash : user.getPasswordHash());
        if (user == null || !passwordMatches)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.");
        return response(user);
    }

    @Transactional
    public AuthResponse loginWithGoogle(String subject, String emailInput, boolean emailVerified, String nameInput) {
        if (!emailVerified || subject == null || subject.isBlank() || subject.length() > 255
                || emailInput == null || !emailInput.matches("(?i)^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google account email could not be verified.");
        String email = emailInput.trim().toLowerCase(Locale.ROOT);
        String name = nameInput == null ? "" : nameInput.trim();
        if (name.length() < 2 || name.length() > 100 || containsUnsafeText(name))
            name = email.substring(0, email.indexOf('@'));

        User user = users.findByAuthProviderAndProviderSubject("GOOGLE", subject).orElse(null);
        if (user == null) {
            user = users.findByEmailIgnoreCase(email).orElse(null);
            if (user != null && user.getProviderSubject() != null
                    && !("GOOGLE".equals(user.getAuthProvider()) && subject.equals(user.getProviderSubject())))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This email is linked to another sign-in provider.");
            if (user == null) {
                user = new User();
                user.setEmail(email);
                user.setUsername(usernameFor(email));
                user.setPasswordHash(passwords.encode(UUID.randomUUID().toString()));
                user.setRole(Role.FAN);
            }
            user.setAuthProvider("GOOGLE");
            user.setProviderSubject(subject);
        }
        if (user.getDisplayName() == null || user.getDisplayName().isBlank()) user.setDisplayName(name);
        try { users.saveAndFlush(user); }
        catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Could not link this Google account safely. Try logging in with your existing account first.");
        }
        return response(user);
    }

    private AuthResponse response(User user) {
        return new AuthResponse(tokens.issue(user), new AuthUser(user.getId(),
                user.getDisplayName() == null ? user.getUsername() : user.getDisplayName(), user.getEmail(), user.getRole()));
    }

    private String usernameFor(String email) {
        String local = email.substring(0, email.indexOf('@')).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        if (local.length() > 38) local = local.substring(0, 38);
        return local + "_" + UUID.nameUUIDFromBytes(email.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString().substring(0, 8);
    }

    private boolean containsUnsafeText(String value) {
        return value.codePoints().anyMatch(Character::isISOControl)
                || value.matches("(?s).*<\\s*/?\\s*[A-Za-z][^>]*>.*");
    }

    public record AuthUser(UUID id, String name, String email, Role role) {}
    public record AuthResponse(String token, AuthUser user) {}
}
