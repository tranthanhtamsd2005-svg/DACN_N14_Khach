package com.homemate.homemate_api.auth;

public interface OtpSender {
    void send(long challengeId, String phone, String code);
    boolean available();
}
