package com.samsung.api.server;

import com.samsung.api.server.db.AppDatabase;
import com.samsung.api.server.db.Repository;

import java.nio.file.Path;
import java.nio.file.Paths;

import fi.iki.elonen.NanoHTTPD;

public final class ApiEngine {
    public static final int DEFAULT_PORT = 3000;
    /** Таймаут чтения запроса (мс); загрузка обложки/аватара в base64. */
    public static final int SOCKET_READ_TIMEOUT_MS = 60_000;

    private static ApiHttpServer server;
    private static Repository repository;
    private static AppDatabase database;

    /** Запрет создания экземпляров. */
    private ApiEngine() {
    }

    /** Возвращает репозиторий БД; доступен только после {@link #start()}. */
    public static Repository repository() {
        if (repository == null) {
            throw new IllegalStateException("Server not started");
        }
        return repository;
    }

    /** Проверяет, запущен ли HTTP-сервер. */
    public static boolean isRunning() {
        return server != null;
    }

    /** Запускает сервер на порту из переменной окружения {@code PORT} или {@link #DEFAULT_PORT}. */
    public static synchronized void start() {
        start(resolvePort());
    }

    /** Определяет порт: {@code PORT} из окружения или {@link #DEFAULT_PORT}. */
    public static int resolvePort() {
        String env = System.getenv("PORT");
        if (env != null && !env.isBlank()) {
            try {
                return Integer.parseInt(env.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return DEFAULT_PORT;
    }

    /** Инициализирует SQLite, репозиторий и HTTP-сервер на указанном порту. */
    public static synchronized void start(int port) {
        if (server != null) {
            return;
        }
        try {
            Path dbPath = Paths.get("data", "app.sqlite");
            database = new AppDatabase(dbPath);
            repository = new Repository(database);
            server = new ApiHttpServer(port, repository);
            server.start(SOCKET_READ_TIMEOUT_MS, false);
        } catch (Exception e) {
            server = null;
            repository = null;
            database = null;
            if (isAddressInUse(e)) {
                throw new RuntimeException(
                        "Port " + port + " is already in use. Stop the other server instance "
                                + "(red Stop in Run) or run: netstat -ano | findstr :" + port,
                        e
                );
            }
            throw new RuntimeException("Failed to start HTTP server on port " + port, e);
        }
    }

    /** Определяет, занят ли порт (BindException или текст «address already in use»). */
    private static boolean isAddressInUse(Throwable e) {
        while (e != null) {
            if (e instanceof java.net.BindException) {
                return true;
            }
            String msg = e.getMessage();
            if (msg != null && msg.toLowerCase().contains("address already in use")) {
                return true;
            }
            e = e.getCause();
        }
        return false;
    }

    /** Останавливает HTTP-сервер и освобождает ресурсы БД. */
    public static synchronized void stop() {
        if (server != null) {
            server.stop();
            server = null;
            repository = null;
            database = null;
        }
    }
}
