package com.krikbuzz.core;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Password hashing (PBKDF2) and signed, expiring bearer tokens (HMAC-SHA256), using only the JDK. */
public final class Crypto {
    private static final int ITERATIONS = 210_000;
    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();

    private Crypto() {}

    public static String hashPassword(String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return ENC.encodeToString(salt) + ":" + ENC.encodeToString(pbkdf2(password, salt));
    }

    public static boolean checkPassword(String password, String stored) {
        String[] p = stored.split(":");
        return MessageDigest.isEqual(pbkdf2(password, DEC.decode(p[0])), DEC.decode(p[1]));
    }

    public static String sign(long userId, long expiresAt, String secret) {
        String payload = userId + "." + expiresAt;
        return payload + "." + ENC.encodeToString(hmac(payload, secret));
    }

    /** Returns the user id, or null if the token is malformed, forged or expired. */
    public static Long verify(String token, String secret, long now) {
        try {
            String[] p = token.split("\\.");
            if (p.length != 3 || !MessageDigest.isEqual(hmac(p[0] + "." + p[1], secret), DEC.decode(p[2]))) return null;
            return Long.parseLong(p[1]) > now ? Long.valueOf(p[0]) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static byte[] pbkdf2(String password, byte[] salt) {
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] hmac(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
