package com.homemate.homemate_api.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AuthCrypto {
    private final SecureRandom random = new SecureRandom();
    private final byte[] key;

    public AuthCrypto(@Value("${auth.signing-key:}") String configuredKey) {
        // Keep public catalogue APIs available, but fail closed on every auth operation.
        this.key = configuredKey.isBlank() ? null : configuredKey.getBytes(StandardCharsets.UTF_8);
    }

    public boolean configured() {
        return key != null && key.length >= 32;
    }

    public String otp() {
        return "%06d".formatted(random.nextInt(1_000_000));
    }

    public String randomToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String digest(String purpose, String value) {
        requireKey();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    mac.doFinal((purpose + ":" + value).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot compute authentication digest", ex);
        }
    }

    public boolean matches(String expected, String purpose, String value) {
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                digest(purpose, value).getBytes(StandardCharsets.US_ASCII));
    }

    // Signed, short-lived proof. The database row supplies one-time state.
    public String signedProof(long otpId, String phone, Instant expiresAt) {
        String body = otpId + ":" + phone + ":" + expiresAt.getEpochSecond();
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(body.getBytes(StandardCharsets.UTF_8));
        return encoded + "." + digest("registration-proof", encoded);
    }

    public long checkedProof(String proof, String phone, Instant now) {
        try {
            String[] parts = proof.split("\\.", -1);
            if (parts.length != 2 || !matches(parts[1], "registration-proof", parts[0])) return -1;
            String[] body = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8).split(":", -1);
            if (body.length != 3 || !phone.equals(body[1]) || Long.parseLong(body[2]) <= now.getEpochSecond()) return -1;
            return Long.parseLong(body[0]);
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    public String signedAccess(long sessionId, String accountId, Instant expiresAt) {
        String safeId = Base64.getUrlEncoder().withoutPadding().encodeToString(accountId.getBytes(StandardCharsets.UTF_8));
        String body = sessionId + ":" + safeId + ":" + expiresAt.getEpochSecond();
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(body.getBytes(StandardCharsets.UTF_8));
        return encoded + "." + digest("access-token", encoded);
    }

    public Access checkedAccess(String token, Instant now) {
        if (!configured()) return null;
        try {
            String[] parts = token.split("\\.", -1);
            if (parts.length != 2 || !matches(parts[1], "access-token", parts[0])) return null;
            String[] body = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8).split(":", -1);
            if (body.length != 3 || body[1].isBlank() || Long.parseLong(body[2]) <= now.getEpochSecond()) return null;
            String accountId = new String(Base64.getUrlDecoder().decode(body[1]), StandardCharsets.UTF_8);
            if (accountId.isBlank()) return null;
            return new Access(Long.parseLong(body[0]), accountId);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    public record Access(long sessionId, String accountId) { }

    private void requireKey() {
        if (!configured()) throw new AuthUnavailableException("AUTH_SIGNING_KEY chưa được cấu hình (ít nhất 32 byte)");
    }
}
