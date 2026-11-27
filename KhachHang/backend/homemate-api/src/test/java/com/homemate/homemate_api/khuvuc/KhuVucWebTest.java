package com.homemate.homemate_api.khuvuc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.homemate.homemate_api.auth.AuthService;
import com.homemate.homemate_api.auth.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(KhuVucController.class)
@Import(SecurityConfig.class)
class KhuVucWebTest {
    @Autowired MockMvc mvc;
    @MockitoBean AuthService authService;
    @MockitoBean KhuVucService service;

    @Test
    void publicGetReturnsOnlyCodeAndDisplayName() throws Exception {
        when(service.getActiveRegions()).thenReturn(List.of(new KhuVucResponse("KV01", "Khu vực A")));
        mvc.perform(get("/api/khu-vuc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].maKhuVuc").value("KV01"))
                .andExpect(jsonPath("$[0].tenKhuVuc").value("Khu vực A"))
                .andExpect(jsonPath("$[0].length()").value(2));
    }

    @Test
    void emptyListReturnsJsonArray() throws Exception {
        when(service.getActiveRegions()).thenReturn(List.of());
        mvc.perform(get("/api/khu-vuc"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }
}
