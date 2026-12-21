package com.krickbuzz.live.auth;

import com.krickbuzz.live.entity.Role;
import com.krickbuzz.live.entity.User;
import com.krickbuzz.live.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.UUID;

/** Creates/promotes the operator-specified admin only from private server environment variables. */
@Component
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String email;
    private final String password;
    private final String name;

    public AdminBootstrap(UserRepository users, PasswordEncoder passwords,
                          @Value("${app.auth.admin-email:}") String email,
                          @Value("${app.auth.admin-password:}") String password,
                          @Value("${app.auth.admin-name:Match Admin}") String name) {
        this.users = users; this.passwords = passwords; this.email = email.trim().toLowerCase(Locale.ROOT);
        this.password = password; this.name = name;
    }

    @Override public void run(ApplicationArguments args) {
        if (email.isBlank() && (password == null || password.isBlank())) return;
        int passwordBytes = password == null ? 0 : password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        if (email.isBlank() || passwordBytes < 12 || passwordBytes > 72)
            throw new IllegalStateException("Configure both ADMIN_EMAIL and a 12–72 character ADMIN_PASSWORD to provision the admin account.");
        User user = users.findByEmailIgnoreCase(email).orElseGet(() -> {
            User created = new User();
            created.setEmail(email);
            created.setUsername("admin_" + UUID.nameUUIDFromBytes(email.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString().substring(0, 8));
            return created;
        });
        user.setDisplayName(name);
        user.setPasswordHash(passwords.encode(password));
        user.setRole(Role.ADMIN);
        users.saveAndFlush(user);
        log.info("Provisioned configured ADMIN account for {}", email);
    }
}
