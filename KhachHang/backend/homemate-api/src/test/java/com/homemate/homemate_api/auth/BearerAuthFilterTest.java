package com.homemate.homemate_api.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class BearerAuthFilterTest {
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void missingOrInvalidBearerDoesNotAuthenticate() throws Exception {
        AuthService service = mock(AuthService.class);
        BearerAuthFilter filter = new BearerAuthFilter(service);
        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        MockHttpServletRequest invalid = new MockHttpServletRequest();
        invalid.addHeader("Authorization", "Bearer invalid");
        filter.doFilter(invalid, new MockHttpServletResponse(), new MockFilterChain());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test void roleComesFromBackendAccount() throws Exception {
        AuthService service = mock(AuthService.class);
        AuthRepository.Account account = new AuthRepository.Account("T1", "Thợ", "0912345678", "THO", "HOAT_DONG");
        when(service.authenticate("valid")).thenReturn(new AuthService.Authenticated(1, account));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer valid");
        new BearerAuthFilter(service).doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        assertTrue(SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .anyMatch(a -> "THO".equals(a.getAuthority())));
    }
}
