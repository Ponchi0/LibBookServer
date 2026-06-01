package com.samsung.api.server;

import com.samsung.api.server.api.ApiRouter;
import com.samsung.api.server.db.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import fi.iki.elonen.NanoHTTPD;

public final class ApiHttpServer extends NanoHTTPD {
    private final ApiRouter router;

    /** Создаёт HTTP-сервер на всех интерфейсах ({@code 0.0.0.0}) с маршрутизатором API. */
    public ApiHttpServer(int port, Repository repo) {
        super("0.0.0.0", port);
        setTempFileManagerFactory(ProjectTempFileManager::new);
        this.router = new ApiRouter(repo);
    }

    /** Обрабатывает входящий запрос: парсит query/body и передаёт в {@link ApiRouter}. */
    @Override
    public Response serve(IHTTPSession session) {
        try {
            Method method = session.getMethod();
            String uri = session.getUri();
            Map<String, List<String>> params = session.getParameters();
            Map<String, String> query = new HashMap<>();
            if (params != null) {
                for (Map.Entry<String, List<String>> e : params.entrySet()) {
                    if (e.getValue() != null && !e.getValue().isEmpty()) {
                        query.put(e.getKey(), e.getValue().get(0));
                    }
                }
            }
            String body = readBody(session);
            return router.route(method, uri, query, body);
        } catch (Exception e) {
            e.printStackTrace();
            String msg = e.getMessage() != null ? e.getMessage() : "server error";
            try {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("error", msg);
                return newFixedLengthResponse(
                        Response.Status.INTERNAL_ERROR,
                        "application/json; charset=utf-8",
                        o.toString()
                );
            } catch (Exception ignored) {
                return newFixedLengthResponse(
                        Response.Status.INTERNAL_ERROR,
                        MIME_PLAINTEXT,
                        "server error"
                );
            }
        }
    }

    /**
     * NanoHTTPD требует {@link IHTTPSession#parseBody} для POST/PUT — чтение через
     * {@link IHTTPSession#getInputStream()} в serve() зависает до таймаута.
     */
    private static String readBody(IHTTPSession session) throws Exception {
        if (session.getMethod() != Method.POST && session.getMethod() != Method.PUT) {
            return null;
        }
        Map<String, String> files = new HashMap<>();
        session.parseBody(files);
        String postData = files.get("postData");
        return postData != null ? postData : "";
    }
}
