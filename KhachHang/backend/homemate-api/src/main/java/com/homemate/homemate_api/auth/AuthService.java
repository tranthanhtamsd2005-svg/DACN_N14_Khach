package com.homemate.homemate_api.auth;

import java.time.Instant;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final AuthRepository repo;
    private final AuthCrypto crypto;
    private final OtpSender sender;
    private final OtpRateLimiter rateLimiter;

    public AuthService(AuthRepository repo, AuthCrypto crypto, OtpSender sender, OtpRateLimiter rateLimiter) {
        this.repo = repo;
        this.crypto = crypto;
        this.sender = sender;
        this.rateLimiter = rateLimiter;
    }

    public static String phone(String raw) {
        if (raw == null) throw bad("Số điện thoại không hợp lệ");
        String value = raw.trim();
        if (value.matches("\\+84[35789][0-9]{8}")) value = "0" + value.substring(3);
        if (!value.matches("0[35789][0-9]{8}")) throw bad("Số điện thoại không hợp lệ");
        return value;
    }

    private static String purpose(String value) {
        if (!"DANG_NHAP".equals(value) && !"DANG_KY".equals(value)) throw bad("Mục đích OTP không hợp lệ");
        return value;
    }

    private static String role(String value) {
        if (!"KHACH".equals(value) && !"THO".equals(value)) throw bad("Vai trò không hợp lệ");
        return value;
    }

    @Transactional
    public OtpRequestResult requestOtp(String rawPhone, String rawPurpose, String rawRole, String ip) {
        String phone = phone(rawPhone);
        String purpose = purpose(rawPurpose);
        String role = role(rawRole);
        if (!crypto.configured() || !sender.available()) throw new AuthUnavailableException("Dịch vụ OTP chưa sẵn sàng");
        Instant now = Instant.now();
        rateLimiter.check(ip, now);
        repo.lockPhone(phone);
        AuthRepository.Account account = repo.accountByPhone(phone);
        if ("DANG_NHAP".equals(purpose)) {
            if (account == null || !role.equals(account.role()) || !"HOAT_DONG".equals(account.status()))
                throw bad("Không thể gửi mã cho tài khoản này");
        } else {
            if (account != null) throw new AuthInputException(HttpStatus.CONFLICT, "Số điện thoại đã đăng ký");
            if ("THO".equals(role)) throw new AuthUnavailableException("Đăng ký Thợ cần dịch vụ lưu giấy tờ được kiểm soát");
        }
        AuthRepository.Otp previous = repo.latestOtp(phone, purpose);
        if (previous != null && previous.createdAt().isAfter(now.minusSeconds(60)))
            throw new AuthInputException(HttpStatus.TOO_MANY_REQUESTS, "Vui lòng đợi trước khi gửi lại mã");
        if (repo.requestsSince(phone, now.minusSeconds(3600)) >= 5)
            throw new AuthInputException(HttpStatus.TOO_MANY_REQUESTS, "Đã vượt số lần gửi mã trong một giờ");
        String code = crypto.otp();
        String hash = crypto.digest("otp:" + phone + ":" + purpose, code);
        long id = repo.insertOtp(phone, purpose, hash, now);
        sender.send(id, phone, code);
        return new OtpRequestResult(id, 300);
    }

    @Transactional(noRollbackFor = AuthInputException.class)
    public VerificationResult verify(String rawPhone, String rawPurpose, String rawRole, String code) {
        String phone = phone(rawPhone);
        String purpose = purpose(rawPurpose);
        String role = role(rawRole);
        if (code == null || !code.matches("[0-9]{6}")) throw bad("Mã OTP không hợp lệ");
        Instant now = Instant.now();
        repo.lockPhone(phone);
        AuthRepository.Otp otp = repo.latestOtp(phone, purpose);
        if (otp == null || otp.usedAt() != null || !otp.expiresAt().isAfter(now) || otp.wrongAttempts() >= 5)
            throw bad("Mã OTP không còn hiệu lực");
        if (!crypto.matches(otp.hash(), "otp:" + phone + ":" + purpose, code)) {
            repo.incrementWrong(otp.id());
            throw bad("Mã OTP không đúng");
        }
        if ("DANG_NHAP".equals(purpose)) {
            AuthRepository.Account account = repo.accountByPhone(phone);
            if (account == null || !role.equals(account.role()) || !"HOAT_DONG".equals(account.status()))
                throw new AuthInputException(HttpStatus.FORBIDDEN, "Tài khoản không đủ điều kiện");
            repo.consumeOtp(otp.id(), now);
            return new VerificationResult(issue(account, now), null);
        }
        if (repo.accountByPhone(phone) != null) throw new AuthInputException(HttpStatus.CONFLICT, "Số điện thoại đã đăng ký");
        if ("THO".equals(role)) throw new AuthUnavailableException("Đăng ký Thợ chưa sẵn sàng");
        repo.consumeOtp(otp.id(), now);
        return new VerificationResult(null, crypto.signedProof(otp.id(), phone, now.plusSeconds(600)));
    }

    @Transactional
    public Tokens registerCustomer(String rawPhone, String proof, String fullName) {
        String phone = phone(rawPhone);
        String name = fullName == null ? "" : fullName.trim();
        if (name.isEmpty() || name.length() > 120) throw bad("Họ tên không hợp lệ");
        long otpId = crypto.checkedProof(proof == null ? "" : proof, phone, Instant.now());
        if (otpId < 0) throw bad("Bằng chứng xác minh không hợp lệ");
        AuthRepository.Otp otp = repo.otpById(otpId);
        if (otp == null || !"DANG_KY".equals(otp.purpose()) || !phone.equals(otp.phone())
                || otp.usedAt() == null || otp.usedAt().isBefore(Instant.now().minusSeconds(600))) throw bad("Xác minh đã hết hiệu lực");
        if (repo.accountByPhone(phone) != null) throw new AuthInputException(HttpStatus.CONFLICT, "Số điện thoại đã đăng ký");
        String id = "K" + crypto.randomToken().replace("-", "").replace("_", "").substring(0, 18);
        try {
            repo.insertCustomer(id, phone, name);
        } catch (DataIntegrityViolationException ex) {
            throw new AuthInputException(HttpStatus.CONFLICT, "Không thể tạo tài khoản; kiểm tra số điện thoại");
        }
        return issue(new AuthRepository.Account(id, name, phone, "KHACH", "HOAT_DONG"), Instant.now());
    }

    @Transactional
    public Tokens refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.length() < 32) throw unauthorized();
        String oldHash = crypto.digest("refresh", refreshToken);
        AuthRepository.Session session = repo.sessionByRefreshHash(oldHash);
        Instant now = Instant.now();
        if (session == null || session.revokedAt() != null || !session.expiresAt().isAfter(now)) throw unauthorized();
        AuthRepository.Account account = repo.accountById(session.accountId());
        if (account == null || !"HOAT_DONG".equals(account.status())) throw unauthorized();
        String newRefresh = crypto.randomToken();
        if (!repo.rotateSession(session.id(), oldHash, crypto.digest("refresh", newRefresh))) throw unauthorized();
        return new Tokens(crypto.signedAccess(session.id(), account.id(), now.plusSeconds(900)), newRefresh,
                900, account.role());
    }

    @Transactional(readOnly = true)
    public Authenticated authenticate(String accessToken) {
        AuthCrypto.Access access = crypto.checkedAccess(accessToken, Instant.now());
        if (access == null) return null;
        AuthRepository.Session session = repo.session(access.sessionId());
        if (session == null || session.revokedAt() != null || !session.expiresAt().isAfter(Instant.now())
                || !session.accountId().equals(access.accountId())) return null;
        AuthRepository.Account account = repo.accountById(access.accountId());
        if (account == null || !"HOAT_DONG".equals(account.status())) return null;
        return new Authenticated(session.id(), account);
    }

    @Transactional
    public void logout(long sessionId) { repo.revokeSession(sessionId, Instant.now()); }

    private Tokens issue(AuthRepository.Account account, Instant now) {
        String refresh = crypto.randomToken();
        long sessionId = repo.insertSession(account.id(), crypto.digest("refresh", refresh), now, now.plusSeconds(30L * 86400));
        return new Tokens(crypto.signedAccess(sessionId, account.id(), now.plusSeconds(900)), refresh, 900, account.role());
    }

    private static AuthInputException bad(String message) { return new AuthInputException(HttpStatus.BAD_REQUEST, message); }
    private static AuthInputException unauthorized() { return new AuthInputException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập không hợp lệ"); }

    public record OtpRequestResult(long maOtp, int hetHanSauGiay) { }
    public record VerificationResult(Tokens phien, String bangChungDangKy) { }
    public record Tokens(String accessToken, String refreshToken, int hetHanSauGiay, String vaiTro) { }
    public record Authenticated(long sessionId, AuthRepository.Account account) { }
}
