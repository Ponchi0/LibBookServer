package com.samsung.api.server;

public final class Main {
    /** Точка входа: запуск API-сервера, вывод URL и ожидание завершения процесса. */
    public static void main(String[] args) {
        int port = ApiEngine.resolvePort();
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                System.err.println("Invalid port, using default " + ApiEngine.DEFAULT_PORT);
                port = ApiEngine.DEFAULT_PORT;
            }
        }
        ApiEngine.start(port);
        NetworkInfo.printStartupUrls(port);
        Runtime.getRuntime().addShutdownHook(new Thread(ApiEngine::stop, "api-shutdown"));
        try {
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
