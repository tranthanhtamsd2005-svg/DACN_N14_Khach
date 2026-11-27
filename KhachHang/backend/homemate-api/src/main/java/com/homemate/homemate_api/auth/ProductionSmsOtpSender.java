package com.homemate.homemate_api.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!dev & !test")
public class ProductionSmsOtpSender implements OtpSender {
    @Override public boolean available() { return false; }
    @Override public void send(long challengeId, String phone, String code) {
        throw new AuthUnavailableException("Nhà cung cấp SMS chưa được cấu hình");
    }
}
