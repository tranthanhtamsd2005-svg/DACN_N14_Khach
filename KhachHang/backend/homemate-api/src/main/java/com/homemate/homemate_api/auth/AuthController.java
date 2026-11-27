package com.homemate.homemate_api.auth;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService service;
    public AuthController(AuthService service) { this.service = service; }

    @PostMapping("/yeu-cau-otp")
    public AuthService.OtpRequestResult request(@RequestBody OtpRequest request, HttpServletRequest servletRequest) {
        return service.requestOtp(request.soDienThoai(), request.mucDich(), request.vaiTro(), servletRequest.getRemoteAddr());
    }

    @PostMapping("/xac-minh-otp")
    public AuthService.VerificationResult verify(@RequestBody OtpVerification request) {
        return service.verify(request.soDienThoai(), request.mucDich(), request.vaiTro(), request.otp());
    }

    @PostMapping("/dang-ky")
    public AuthService.Tokens register(@RequestBody CustomerRegistration request) {
        if (!"KHACH".equals(request.vaiTro()))
            throw new AuthInputException(HttpStatus.FORBIDDEN, "Đăng ký vai trò này chưa được hỗ trợ");
        return service.registerCustomer(request.soDienThoai(), request.bangChungDangKy(), request.hoTen());
    }

    @PostMapping("/lam-moi")
    public AuthService.Tokens refresh(@RequestBody RefreshRequest request) {
        return service.refresh(request.refreshToken());
    }

    @PostMapping("/dang-xuat")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal AuthService.Authenticated user) {
        service.logout(user.sessionId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AuthService.Authenticated user) {
        AuthRepository.Account account = user.account();
        return new MeResponse(account.id(), account.name(), account.phone(), account.role());
    }

    @ExceptionHandler(AuthInputException.class)
    public ResponseEntity<Map<String, String>> inputError(AuthInputException ex) {
        return ResponseEntity.status(ex.status()).body(Map.of("loi", ex.getMessage()));
    }

    @ExceptionHandler(AuthUnavailableException.class)
    public ResponseEntity<Map<String, String>> unavailable(AuthUnavailableException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("loi", ex.getMessage()));
    }

    public record OtpRequest(String soDienThoai, String mucDich, String vaiTro) { }
    public record OtpVerification(String soDienThoai, String mucDich, String vaiTro, String otp) { }
    public record CustomerRegistration(String soDienThoai, String bangChungDangKy, String hoTen, String vaiTro) { }
    public record RefreshRequest(String refreshToken) { }
    public record MeResponse(String maTaiKhoan, String hoTen, String soDienThoai, String vaiTro) { }
}
