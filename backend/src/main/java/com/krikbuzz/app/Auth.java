package com.krikbuzz.app;

import com.krikbuzz.core.Crypto;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
public class Auth implements ApplicationRunner {
    private static final long TTL_MS = 7L * 24 * 60 * 60 * 1000;

    private final Store store;
    private final String secret;
    private final String adminEmail;
    private final String adminPassword;

    public Auth(Store store, @Value("${app.token-secret}") String secret,
                @Value("${app.admin-email}") String adminEmail, @Value("${app.admin-password}") String adminPassword) {
        this.store = store;
        // With no TOKEN_SECRET, tokens stop working after a restart, but none can be forged.
        this.secret = secret.isBlank() ? UUID.randomUUID().toString() + UUID.randomUUID() : secret;
        this.adminEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!adminEmail.isBlank() && !adminPassword.isBlank() && store.userByEmail(adminEmail) == null) {
            store.createUser(adminEmail, "Admin", Crypto.hashPassword(adminPassword), "admin");
        }
    }

    public Map<String, Object> signup(String email, String password, String name) {
        if (email == null || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || email.length() > 200
                || password == null || password.length() < 6 || password.length() > 100
                || name == null || name.isBlank() || name.length() > 60) {
            throw new ApiException(400, "Need a valid email, a password of 6+ characters and a name");
        }
        String key = email.toLowerCase(Locale.ROOT);
        if (key.equals(adminEmail)) throw new ApiException(409, "Email already registered");
        try {
            store.createUser(key, name.trim(), Crypto.hashPassword(password), "fan");
        } catch (DuplicateKeyException e) {
            throw new ApiException(409, "Email already registered");
        }
        return session(store.userByEmail(key));
    }

    public Map<String, Object> login(String email, String password) {
        Store.User user = email == null ? null : store.userByEmail(email.toLowerCase(Locale.ROOT));
        if (user == null || password == null || !Crypto.checkPassword(password, user.passwordHash())) {
            throw new ApiException(401, "Wrong email or password");
        }
        return session(user);
    }

    /** The role is read from the database on every request, never trusted from the client. */
    public Store.User require(String header) {
        if (header != null && header.startsWith("Bearer ")) {
            Long id = Crypto.verify(header.substring(7), secret, System.currentTimeMillis());
            Store.User user = id == null ? null : store.userById(id);
            if (user != null) return user;
        }
        throw new ApiException(401, "Log in first");
    }

    public Store.User requireAdmin(String header) {
        Store.User user = require(header);
        if (!"admin".equals(user.role())) throw new ApiException(403, "Admin only");
        return user;
    }

    private Map<String, Object> session(Store.User user) {
        String token = Crypto.sign(user.id(), System.currentTimeMillis() + TTL_MS, secret);
        return Map.of("token", token, "user", user.toJson());
    }
}
