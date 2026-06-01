package com.samsung.api.server;

/**
 * Mirrors Node.js behaviour: {@code devCode} is returned when not in production.
 */
public final class ServerConfig {
    /** Запрет создания экземпляров. */
    private ServerConfig() {
    }

    /** {@code true}, если не production ({@code NODE_ENV} или {@code samsung.api.env}). */
    public static boolean isDev() {
        String nodeEnv = System.getenv("NODE_ENV");
        if (nodeEnv != null && "production".equalsIgnoreCase(nodeEnv.trim())) {
            return false;
        }
        String prop = System.getProperty("samsung.api.env");
        if (prop != null && "production".equalsIgnoreCase(prop.trim())) {
            return false;
        }
        return true;
    }
}
