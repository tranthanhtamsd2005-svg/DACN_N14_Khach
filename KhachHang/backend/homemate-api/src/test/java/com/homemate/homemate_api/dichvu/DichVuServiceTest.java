package com.homemate.homemate_api.dichvu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class DichVuServiceTest {
    private final DichVuRepository repository = mock(DichVuRepository.class);
    private final DichVuService service = new DichVuService(repository);

    @Test
    void existingCategoryWithoutActiveServicesReturnsEmptyList() {
        when(repository.activeCategoryExists("DM_TEST")).thenReturn(true);
        when(repository.findByCategory("DM_TEST")).thenReturn(List.of());

        assertEquals(List.of(), service.getByCategory("DM_TEST"));
    }

    @Test
    void missingCategoryAndServiceReturnNotFound() {
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class,
                        () -> service.getByCategory("DM_KHONG_CO")).getStatusCode());
        when(repository.findByCode("DV_KHONG_CO")).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class,
                        () -> service.getByCode("DV_KHONG_CO")).getStatusCode());
    }

    @Test
    void blankQueryIsRejectedWithoutDatabaseAccess() {
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> service.search("  ")).getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void queryWithoutLettersOrDigitsIsRejectedAfterNormalization() {
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> service.search("\u0301")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> service.search("%")).getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void searchNormalizesVietnameseAndLimitsResults() {
        when(repository.search("sua dien", 30)).thenReturn(List.of());

        assertEquals(List.of(), service.search("  SỬA ĐIỆN  "));
        verify(repository).search("sua dien", 30);
    }
}
