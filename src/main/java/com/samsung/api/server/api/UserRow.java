package com.samsung.api.server.api;

public final class UserRow {
    public final long id;
    public final String email;
    public final String name;
    public final String iconMime;
    public final byte[] iconData;

    /** Строка пользователя из БД (без пароля). */
    public UserRow(long id, String email, String name,
                   String iconMime, byte[] iconData) {
        this.id = id;
        this.email = email;
        this.name = name;
        this.iconMime = iconMime;
        this.iconData = iconData;
    }
}
