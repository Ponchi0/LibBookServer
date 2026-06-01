package com.samsung.api.server.api;

import at.favre.lib.crypto.bcrypt.BCrypt;

public final class PasswordHasher {
    private static final int COST = 10;

    /** Запрет создания экземпляров. */
    private PasswordHasher() {
    }

    /** Хеширует пароль через BCrypt (cost 10). */
    public static String hash(String password) {
        return BCrypt.withDefaults().hashToString(COST, password.toCharArray());
    }

    /** Сверяет пароль с BCrypt-хешем или с устаревшим plain-text в БД. */
    public static boolean verify(String password, String hash) {
        if (password == null || hash == null || hash.isEmpty()) {
            return false;
        }
        if (hash.startsWith("$2a$") || hash.startsWith("$2b$") || hash.startsWith("$2y$")) {
            return BCrypt.verifyer().verify(password.toCharArray(), hash).verified;
        }
        // Legacy DB: password stored as plain text before bcrypt migration
        return password.equals(hash);
    }
}
