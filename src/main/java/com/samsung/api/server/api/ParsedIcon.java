package com.samsung.api.server.api;

public final class ParsedIcon {
    public final String mime;
    public final byte[] data;

    /** Распарсенная иконка: MIME-тип и бинарные данные. */
    public ParsedIcon(String mime, byte[] data) {
        this.mime = mime;
        this.data = data;
    }
}
