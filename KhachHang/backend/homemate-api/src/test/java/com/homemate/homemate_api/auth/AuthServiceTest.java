package com.homemate.homemate_api.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AuthServiceTest {
    private AuthRepository repo;
    private OtpSender sender;
    private AuthCrypto crypto;
    private AuthService service;
    private final AuthRepository.Account customer = new AuthRepository.Account("K1", "Khách", "0912345678", "KHACH", "HOAT_DONG");

    @BeforeEach
    void setup() {
        repo = mock(AuthRepository.class);
        sender = mock(OtpSender.class);
        crypto = new AuthCrypto("0123456789abcdef0123456789abcdef");
        service = new AuthService(repo, crypto, sender, new OtpRateLimiter());
    }

    @Test void requestCreatesRandomHashedOtp() {
        when(sender.available()).thenReturn(true);
        when(repo.accountByPhone("0912345678")).thenReturn(customer);
        when(repo.insertOtp(eq("0912345678"), eq("DANG_NHAP"), anyString(), any())).thenReturn(7L);
        assertEquals(7, service.requestOtp("+84912345678", "DANG_NHAP", "KHACH", "127.0.0.1").maOtp());
        ArgumentCaptor<String> sent = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> stored = ArgumentCaptor.forClass(String.class);
        verify(sender).send(eq(7L), eq("0912345678"), sent.capture());
        verify(repo).insertOtp(eq("0912345678"), eq("DANG_NHAP"), stored.capture(), any());
        assertTrue(sent.getValue().matches("[0-9]{6}"));
        assertNotEquals(sent.getValue(), stored.getValue());
        assertTrue(crypto.matches(stored.getValue(), "otp:0912345678:DANG_NHAP", sent.getValue()));
    }

    @Test void invalidPhoneDoesNotTouchRepository() {
        assertThrows(AuthInputException.class, () -> service.requestOtp("123", "DANG_NHAP", "KHACH", "a"));
        verifyNoInteractions(repo, sender);
    }

    @Test void wrongRoleOrLockedAccountCannotRequest() {
        when(sender.available()).thenReturn(true);
        when(repo.accountByPhone("0912345678")).thenReturn(customer);
        assertThrows(AuthInputException.class, () -> service.requestOtp("0912345678", "DANG_NHAP", "THO", "a"));
        when(repo.accountByPhone("0912345678")).thenReturn(new AuthRepository.Account("K1", "Khách", "0912345678", "KHACH", "BI_KHOA"));
        assertThrows(AuthInputException.class, () -> service.requestOtp("0912345678", "DANG_NHAP", "KHACH", "b"));
        verify(repo, never()).insertOtp(anyString(), anyString(), anyString(), any());
    }

    @Test void duplicateRegistrationAndRapidResendAreRejected() {
        when(sender.available()).thenReturn(true);
        when(repo.accountByPhone("0912345678")).thenReturn(customer);
        assertThrows(AuthInputException.class, () -> service.requestOtp("0912345678", "DANG_KY", "KHACH", "a"));
        when(repo.accountByPhone("0912345678")).thenReturn(null);
        when(repo.latestOtp("0912345678", "DANG_KY")).thenReturn(otp("", Instant.now().plusSeconds(300), null, 0));
        assertThrows(AuthInputException.class, () -> service.requestOtp("0912345678", "DANG_KY", "KHACH", "b"));
    }

    @Test void hourlyPhoneLimitIsEnforced() {
        when(sender.available()).thenReturn(true);
        when(repo.accountByPhone("0912345678")).thenReturn(customer);
        when(repo.requestsSince(eq("0912345678"), any())).thenReturn(5);
        assertThrows(AuthInputException.class, () -> service.requestOtp("0912345678", "DANG_NHAP", "KHACH", "a"));
        verify(repo, never()).insertOtp(anyString(), anyString(), anyString(), any());
    }

    @Test void ipLimiterStopsBulkRequests() {
        OtpRateLimiter limiter = new OtpRateLimiter();
        Instant now = Instant.now();
        for (int i = 0; i < 20; i++) limiter.check("127.0.0.1", now);
        assertThrows(AuthInputException.class, () -> limiter.check("127.0.0.1", now));
    }

    @Test void unavailableSenderFailsClosed() {
        assertThrows(AuthUnavailableException.class, () -> service.requestOtp("0912345678", "DANG_NHAP", "KHACH", "a"));
        verifyNoInteractions(repo);
    }

    @Test void wrongCodeIncrementsAttemptCounter() {
        when(repo.latestOtp("0912345678", "DANG_NHAP")).thenReturn(otp(crypto.digest("otp:0912345678:DANG_NHAP", "123456"), Instant.now().plusSeconds(300), null, 0));
        assertThrows(AuthInputException.class, () -> service.verify("0912345678", "DANG_NHAP", "KHACH", "654321"));
        verify(repo).incrementWrong(1L);
        verify(repo, never()).consumeOtp(anyLong(), any());
    }

    @Test void expiredUsedOrExhaustedCodeIsRejected() {
        for (AuthRepository.Otp value : new AuthRepository.Otp[] {
                otp("x", Instant.now().minusSeconds(1), null, 0),
                otp("x", Instant.now().plusSeconds(300), Instant.now(), 0),
                otp("x", Instant.now().plusSeconds(300), null, 5) }) {
            when(repo.latestOtp("0912345678", "DANG_NHAP")).thenReturn(value);
            assertThrows(AuthInputException.class, () -> service.verify("0912345678", "DANG_NHAP", "KHACH", "123456"));
        }
        verify(repo, never()).consumeOtp(anyLong(), any());
    }

    @Test void correctCodeCreatesSessionOnlyAfterConsumption() {
        when(repo.latestOtp("0912345678", "DANG_NHAP")).thenReturn(otp(crypto.digest("otp:0912345678:DANG_NHAP", "123456"), Instant.now().plusSeconds(300), null, 0));
        when(repo.accountByPhone("0912345678")).thenReturn(customer);
        when(repo.insertSession(eq("K1"), anyString(), any(), any())).thenReturn(20L);
        AuthService.VerificationResult result = service.verify("0912345678", "DANG_NHAP", "KHACH", "123456");
        assertEquals("KHACH", result.phien().vaiTro());
        assertNull(result.bangChungDangKy());
        verify(repo).consumeOtp(eq(1L), any());
        verify(repo).insertSession(eq("K1"), anyString(), any(), any());
    }

    @Test void existingWorkerUsesSameOtpLoginService() {
        var worker = new AuthRepository.Account("T1", "Thợ", "0912345678", "THO", "HOAT_DONG");
        when(repo.latestOtp("0912345678", "DANG_NHAP")).thenReturn(otp(crypto.digest("otp:0912345678:DANG_NHAP", "123456"), Instant.now().plusSeconds(300), null, 0));
        when(repo.accountByPhone("0912345678")).thenReturn(worker);
        when(repo.insertSession(eq("T1"), anyString(), any(), any())).thenReturn(21L);
        assertEquals("THO", service.verify("0912345678", "DANG_NHAP", "THO", "123456").phien().vaiTro());
    }

    @Test void correctCodeDoesNotLoginWrongRoleOrLockedAccount() {
        when(repo.latestOtp("0912345678", "DANG_NHAP")).thenReturn(otp(crypto.digest("otp:0912345678:DANG_NHAP", "123456"), Instant.now().plusSeconds(300), null, 0));
        when(repo.accountByPhone("0912345678")).thenReturn(customer);
        assertThrows(AuthInputException.class, () -> service.verify("0912345678", "DANG_NHAP", "THO", "123456"));
        when(repo.accountByPhone("0912345678")).thenReturn(new AuthRepository.Account("K1", "Khách", "0912345678", "KHACH", "BI_KHOA"));
        assertThrows(AuthInputException.class, () -> service.verify("0912345678", "DANG_NHAP", "KHACH", "123456"));
        verify(repo, never()).insertSession(anyString(), anyString(), any(), any());
    }

    @Test void registrationOtpProducesProofWithoutSession() {
        when(repo.latestOtp("0912345678", "DANG_KY")).thenReturn(new AuthRepository.Otp(1, "0912345678", "DANG_KY",
                crypto.digest("otp:0912345678:DANG_KY", "123456"), 0,
                Instant.now().plusSeconds(300), null, Instant.now()));
        AuthService.VerificationResult result = service.verify("0912345678", "DANG_KY", "KHACH", "123456");
        assertNull(result.phien());
        assertEquals(1, crypto.checkedProof(result.bangChungDangKy(), "0912345678", Instant.now()));
        verify(repo, never()).insertSession(anyString(), anyString(), any(), any());
    }

    @Test void verifiedCustomerRegistrationCreatesCustomerSession() {
        String proof = crypto.signedProof(1L, "0912345678", Instant.now().plusSeconds(300));
        when(repo.otpById(1L)).thenReturn(new AuthRepository.Otp(1, "0912345678", "DANG_KY", "hash", 0,
                Instant.now().plusSeconds(300), Instant.now(), Instant.now()));
        when(repo.insertSession(anyString(), anyString(), any(), any())).thenReturn(15L);
        AuthService.Tokens tokens = service.registerCustomer("0912345678", proof, "Khách Hàng");
        assertEquals("KHACH", tokens.vaiTro());
        verify(repo).insertCustomer(anyString(), eq("0912345678"), eq("Khách Hàng"));
        verify(repo).insertSession(anyString(), anyString(), any(), any());
    }

    @Test void registrationRejectsMissingProofAndDuplicatePhone() {
        assertThrows(AuthInputException.class, () -> service.registerCustomer("0912345678", "broken", "Khách"));
        String proof = crypto.signedProof(1L, "0912345678", Instant.now().plusSeconds(300));
        when(repo.otpById(1L)).thenReturn(new AuthRepository.Otp(1, "0912345678", "DANG_KY", "x", 0,
                Instant.now().plusSeconds(300), Instant.now(), Instant.now()));
        when(repo.accountByPhone("0912345678")).thenReturn(customer);
        assertThrows(AuthInputException.class, () -> service.registerCustomer("0912345678", proof, "Khách"));
        verify(repo, never()).insertCustomer(anyString(), anyString(), anyString());
    }

    @Test void refreshRotatesTokenAndRejectsRevokedSession() {
        String old = crypto.randomToken();
        String hash = crypto.digest("refresh", old);
        when(repo.sessionByRefreshHash(hash)).thenReturn(new AuthRepository.Session(1, "K1", hash,
                Instant.now().plusSeconds(300), null));
        when(repo.accountById("K1")).thenReturn(customer);
        when(repo.rotateSession(eq(1L), eq(hash), anyString())).thenReturn(true);
        AuthService.Tokens next = service.refresh(old);
        assertNotEquals(old, next.refreshToken());
        assertEquals("KHACH", next.vaiTro());
        when(repo.sessionByRefreshHash(hash)).thenReturn(new AuthRepository.Session(1, "K1", hash,
                Instant.now().plusSeconds(300), Instant.now()));
        assertThrows(AuthInputException.class, () -> service.refresh(old));
    }

    @Test void revokedOrLockedSessionCannotAuthenticate() {
        String access = crypto.signedAccess(1, "K1", Instant.now().plusSeconds(300));
        when(repo.session(1)).thenReturn(new AuthRepository.Session(1, "K1", "hash", Instant.now().plusSeconds(300), Instant.now()));
        assertNull(service.authenticate(access));
        when(repo.session(1)).thenReturn(new AuthRepository.Session(1, "K1", "hash", Instant.now().plusSeconds(300), null));
        when(repo.accountById("K1")).thenReturn(new AuthRepository.Account("K1", "Khách", "0912345678", "KHACH", "BI_KHOA"));
        assertNull(service.authenticate(access));
    }

    @Test void registrationProofIsBoundToPhoneAndExpires() {
        String proof = crypto.signedProof(7L, "0912345678", Instant.now().plusSeconds(60));
        assertEquals(7L, crypto.checkedProof(proof, "0912345678", Instant.now()));
        assertEquals(-1L, crypto.checkedProof(proof, "0987654321", Instant.now()));
        assertEquals(-1L, crypto.checkedProof(proof, "0912345678", Instant.now().plusSeconds(61)));
    }

    @Test void tamperedOrExpiredAccessTokenIsRejected() {
        String token = crypto.signedAccess(10, "K1", Instant.now().plusSeconds(60));
        assertNotNull(crypto.checkedAccess(token, Instant.now()));
        assertNull(crypto.checkedAccess(token + "x", Instant.now()));
        assertNull(crypto.checkedAccess(token, Instant.now().plusSeconds(61)));
    }

    private AuthRepository.Otp otp(String hash, Instant expiry, Instant used, int wrong) {
        return new AuthRepository.Otp(1, "0912345678", "DANG_NHAP", hash, wrong, expiry, used, Instant.now());
    }
}
