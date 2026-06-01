package com.samsung.api.server.api;

public final class VerificationCodeEntry {
    public final String code;
    public final long expiresAt;

    /** Сохранённый код подтверждения и время истечения (epoch ms). */
    public VerificationCodeEntry(String code, long expiresAt) {
        this.code = code;
        this.expiresAt = expiresAt;
    }
}
