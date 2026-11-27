package com.homemate.homemate_api.donhang;

import java.util.Map;

import com.homemate.homemate_api.auth.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@RestController
public class DonHangController {
    private final DonHangService service;

    public DonHangController(DonHangService service) { this.service = service; }

    @GetMapping("/api/don-hang/cua-toi")
    public java.util.List<DonHangResponse> mine(@AuthenticationPrincipal AuthService.Authenticated user) {
        if (user == null) throw new DonHangInputException(HttpStatus.UNAUTHORIZED, "Cần đăng nhập");
        return service.myOrders(user.account().id());
    }

    @GetMapping("/api/don-hang/{maDon}")
    public DonHangDetailResponse detail(@AuthenticationPrincipal AuthService.Authenticated user,
                                        @PathVariable String maDon) {
        if (user == null) throw new DonHangInputException(HttpStatus.UNAUTHORIZED, "Cần đăng nhập");
        return service.myOrder(user.account().id(), maDon);
    }

    @PostMapping("/api/don-hang")
    public ResponseEntity<DonHangResponse> create(@AuthenticationPrincipal AuthService.Authenticated user,
                                                   @RequestBody TaoDonRequest request) {
        if (user == null) throw new DonHangInputException(HttpStatus.UNAUTHORIZED, "Cần đăng nhập để đặt dịch vụ");
        DonHangService.Creation result = service.create(user.account().id(), request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.order());
    }

    @PostMapping("/api/don-hang/{maDon}/huy")
    public DonHangDetailResponse cancel(@AuthenticationPrincipal AuthService.Authenticated user,
                                        @PathVariable String maDon) {
        if (user == null) throw new DonHangInputException(HttpStatus.UNAUTHORIZED, "Cần đăng nhập để hủy đơn");
        return service.cancel(user.account().id(), maDon);
    }

    @ExceptionHandler(DonHangInputException.class)
    public ResponseEntity<Map<String, String>> inputError(DonHangInputException ex) {
        return ResponseEntity.status(ex.status()).body(Map.of("loi", ex.getMessage()));
    }
}
