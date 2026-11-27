package com.homemate.homemate_api.donhang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class DonHangCancellationServiceTest {
    @Mock DonHangRepository repository;
    @InjectMocks DonHangService service;

    @Test void cancelsOnlyOwnedWaitingOrderAndReturnsSavedHistory() {
        when(repository.lockAccount("K1")).thenReturn(new DonHangRepository.Account("KHACH", "HOAT_DONG"));
        when(repository.findCustomerOrder("K1", "D1"))
                .thenReturn(order("CHO_NHAN"), order("DA_HUY"));
        when(repository.cancelUnassigned("D1", "K1")).thenReturn(true);
        when(repository.findOrderHistory("D1")).thenReturn(List.of());
        assertEquals("DA_HUY", service.cancel("K1", "D1").donHang().trangThai());
        verify(repository).setActor("K1");
        verify(repository).cancelUnassigned("D1", "K1");
    }

    @Test void hidesOtherCustomersOrder() {
        when(repository.lockAccount("K2")).thenReturn(new DonHangRepository.Account("KHACH", "HOAT_DONG"));
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(DonHangInputException.class,
                () -> service.cancel("K2", "D1")).status());
    }

    @Test void rejectsNonCustomer() {
        when(repository.lockAccount("T1")).thenReturn(new DonHangRepository.Account("THO", "HOAT_DONG"));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(DonHangInputException.class,
                () -> service.cancel("T1", "D1")).status());
    }

    @Test void rejectsLockedCustomer() {
        when(repository.lockAccount("K1")).thenReturn(new DonHangRepository.Account("KHACH", "BI_KHOA"));
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(DonHangInputException.class,
                () -> service.cancel("K1", "D1")).status());
    }

    @Test void rejectsAlreadyCancelledOrAcceptedOrder() {
        when(repository.lockAccount("K1")).thenReturn(new DonHangRepository.Account("KHACH", "HOAT_DONG"));
        when(repository.findCustomerOrder("K1", "D1"))
                .thenReturn(order("DA_HUY"), order("DA_NHAN"));
        for (int i = 0; i < 2; i++)
            assertEquals(HttpStatus.CONFLICT, assertThrows(DonHangInputException.class,
                    () -> service.cancel("K1", "D1")).status());
    }

    @Test void rejectsRaceWhenWorkerReceivesOrderFirst() {
        when(repository.lockAccount("K1")).thenReturn(new DonHangRepository.Account("KHACH", "HOAT_DONG"));
        when(repository.findCustomerOrder("K1", "D1")).thenReturn(order("CHO_NHAN"));
        when(repository.cancelUnassigned("D1", "K1")).thenReturn(false);
        assertEquals(HttpStatus.CONFLICT, assertThrows(DonHangInputException.class,
                () -> service.cancel("K1", "D1")).status());
    }

    private static DonHangResponse order(String status) {
        return new DonHangResponse("D1", "request", "S1", "Dịch vụ", "R1",
                "Địa chỉ", "Mô tả", "DAT_NGAY", null, status,
                BigDecimal.ZERO, BigDecimal.ZERO, Instant.now());
    }
}
