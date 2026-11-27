package com.homemate.homemate_api.donhang;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;

import com.homemate.homemate_api.auth.AuthRepository;
import com.homemate.homemate_api.auth.AuthService;
import com.homemate.homemate_api.auth.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DonHangController.class)
@Import(SecurityConfig.class)
class DonHangSecurityWebTest {
    private static final String BODY = """
            {"maYeuCau":"e9d7b736-d4ae-4fe2-8661-ae7008a6d9e3","maDichVu":"DV01",
             "maKhuVuc":"KV01","diaChiChiTiet":"12 Đường A","moTa":"Sửa ổ điện"}
            """;
    @Autowired MockMvc mvc;
    @MockitoBean AuthService authService;
    @MockitoBean DonHangService orderService;

    @Test void unauthenticatedAndInvalidBearerCannotCreateOrder() throws Exception {
        mvc.perform(post("/api/don-hang").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/don-hang").header("Authorization", "Bearer invalid")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test void workerCannotCreateCustomerOrder() throws Exception {
        var worker = new AuthRepository.Account("T1", "Thợ", "0912345678", "THO", "HOAT_DONG");
        when(authService.authenticate("worker")).thenReturn(new AuthService.Authenticated(1, worker));
        mvc.perform(post("/api/don-hang").header("Authorization", "Bearer worker")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test void cancellationRequiresCustomerPrincipal() throws Exception {
        mvc.perform(post("/api/don-hang/D1/huy")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/don-hang/D1/huy").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        var worker = new AuthRepository.Account("T1", "Thợ", "0912345678", "THO", "HOAT_DONG");
        when(authService.authenticate("worker")).thenReturn(new AuthService.Authenticated(1, worker));
        mvc.perform(post("/api/don-hang/D1/huy").header("Authorization", "Bearer worker"))
                .andExpect(status().isForbidden());
    }

    @Test void customerIdentityComesFromPrincipalAndReplayReturnsOk() throws Exception {
        var customer = new AuthRepository.Account("K1", "Khách", "0912345678", "KHACH", "HOAT_DONG");
        when(authService.authenticate("customer")).thenReturn(new AuthService.Authenticated(2, customer));
        var saved = new DonHangResponse("D1", "e9d7b736-d4ae-4fe2-8661-ae7008a6d9e3",
                "DV01", "Sửa điện", "KV01", "12 Đường A", "Sửa ổ điện", "DAT_NGAY", null,
                "CHO_NHAN", BigDecimal.ZERO, BigDecimal.ZERO, Instant.now());
        when(orderService.create(eq("K1"), any(TaoDonRequest.class)))
                .thenReturn(new DonHangService.Creation(saved, true), new DonHangService.Creation(saved, false));
        String injected = BODY.replace("\"moTa\":\"Sửa ổ điện\"",
                "\"moTa\":\"Sửa ổ điện\",\"maKhach\":\"K2\",\"maTho\":\"T1\",\"trangThai\":\"HOAN_THANH\"");
        mvc.perform(post("/api/don-hang").header("Authorization", "Bearer customer")
                        .contentType(MediaType.APPLICATION_JSON).content(injected))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.trangThai").value("CHO_NHAN"));
        mvc.perform(post("/api/don-hang").header("Authorization", "Bearer customer")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
        verify(orderService, org.mockito.Mockito.times(2)).create(eq("K1"), any(TaoDonRequest.class));
    }
}
