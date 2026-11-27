package com.homemate.homemate_api.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@Component
@Profile({"dev", "test"})
public class DevelopmentOtpSender implements OtpSender {
    private final Map<Long, Entry> codes = new ConcurrentHashMap<>();
    private final String devKey;

    public DevelopmentOtpSender(@Value("${auth.dev-otp-key:}") String devKey) { this.devKey = devKey; }

    @Override public boolean available() { return devKey.length() >= 32; }

    @Override public void send(long challengeId, String phone, String code) {
        if (!available()) throw new AuthUnavailableException("DEV_OTP_KEY chưa được cấu hình");
        Instant now = Instant.now();
        codes.entrySet().removeIf(entry -> !entry.getValue().expiresAt.isAfter(now));
        codes.put(challengeId, new Entry(phone, code, now.plusSeconds(300)));
    }

    @RestController
    @Profile({"dev", "test"})
    @RequestMapping("/api/dev/otp")
    public static class LocalDevEndpoint {
        private final DevelopmentOtpSender sender;
        public LocalDevEndpoint(DevelopmentOtpSender sender) { this.sender = sender; }

        @GetMapping("/{id}")
        public Map<String, String> read(@PathVariable long id, @RequestHeader(value = "X-Dev-Otp-Key", required = false) String key,
                                        HttpServletRequest request) {
            String remote = request.getRemoteAddr();
            if (!("127.0.0.1".equals(remote) || "0:0:0:0:0:0:0:1".equals(remote) || "::1".equals(remote))
                    || !sender.available() || key == null
                    || !MessageDigest.isEqual(sender.devKey.getBytes(StandardCharsets.UTF_8), key.getBytes(StandardCharsets.UTF_8))) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            Entry entry = sender.codes.get(id);
            if (entry == null || !entry.expiresAt.isAfter(Instant.now())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            return Map.of("soDienThoai", entry.phone, "otp", entry.code);
        }
    }

    private record Entry(String phone, String code, Instant expiresAt) { }
}
