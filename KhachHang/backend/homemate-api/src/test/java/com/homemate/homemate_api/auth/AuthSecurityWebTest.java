package com.homemate.homemate_api.auth;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.homemate.homemate_api.danhmuc.DanhMucController;
import com.homemate.homemate_api.danhmuc.DanhMucService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({AuthController.class, DanhMucController.class})
@Import(SecurityConfig.class)
class AuthSecurityWebTest {
    @Autowired MockMvc mvc;
    @MockitoBean AuthService authService;
    @MockitoBean DanhMucService categoryService;

    @Test void meWithoutBearerIsUnauthorized() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test void workerApiRejectsCustomerToken() throws Exception {
        var customer = new AuthRepository.Account("K1", "Khách", "0912345678", "KHACH", "HOAT_DONG");
        when(authService.authenticate("valid")).thenReturn(new AuthService.Authenticated(1, customer));
        mvc.perform(get("/api/tho/protected").header("Authorization", "Bearer valid"))
                .andExpect(status().isForbidden());
    }

    @Test void meReturnsBackendRoleForValidBearer() throws Exception {
        var customer = new AuthRepository.Account("K1", "Khách", "0912345678", "KHACH", "HOAT_DONG");
        when(authService.authenticate("valid")).thenReturn(new AuthService.Authenticated(1, customer));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer valid"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.vaiTro").value("KHACH"));
    }

    @Test void unspecifiedApiIsDeniedEvenWithCustomerToken() throws Exception {
        var customer = new AuthRepository.Account("K1", "Khách", "0912345678", "KHACH", "HOAT_DONG");
        when(authService.authenticate("valid")).thenReturn(new AuthService.Authenticated(1, customer));
        mvc.perform(get("/api/chua-trien-khai").header("Authorization", "Bearer valid"))
                .andExpect(status().isForbidden());
    }

    @Test void publicCategoryApiRemainsAvailable() throws Exception {
        when(categoryService.getMainCategories()).thenReturn(List.of());
        mvc.perform(get("/api/danh-muc")).andExpect(status().isOk());
    }
}
