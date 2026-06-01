package com.samsung.api.server.api;

public final class UserBookmarkRow {
    public final long bookId;
    public final Long lastOpenedAt;
    public final String name;
    public final String text;
    public final String iconMime;
    public final byte[] iconData;

    /** Закладка пользователя с краткими данными книги для ответа API. */
    public UserBookmarkRow(long bookId, Long lastOpenedAt, String name, String text,
                           String iconMime, byte[] iconData) {
        this.bookId = bookId;
        this.lastOpenedAt = lastOpenedAt;
        this.name = name;
        this.text = text;
        this.iconMime = iconMime;
        this.iconData = iconData;
    }
}
