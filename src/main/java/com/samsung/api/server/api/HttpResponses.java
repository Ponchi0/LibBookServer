package com.samsung.api.server.api;

import fi.iki.elonen.NanoHTTPD;

public final class HttpResponses {
    /** Запрет создания экземпляров. */
    private HttpResponses() {
    }

    /** Формирует JSON-ответ с заданным HTTP-статусом и CORS-заголовками. */
    public static NanoHTTPD.Response json(int status, String body) {
        NanoHTTPD.Response.IStatus st = statusToIStatus(status);
        NanoHTTPD.Response response = NanoHTTPD.newFixedLengthResponse(
                st,
                "application/json; charset=utf-8",
                body
        );
        addCors(response);
        return response;
    }

    /** JSON-ответ со статусом 200 OK. */
    public static NanoHTTPD.Response jsonOk(String body) {
        return json(200, body);
    }

    /** JSON-ответ с объектом ошибки {@code {errorKey: errorValue}}. */
    public static NanoHTTPD.Response jsonError(int status, String errorKey, String errorValue) throws Exception {
        org.json.JSONObject o = new org.json.JSONObject();
        o.put(errorKey, errorValue);
        return json(status, o.toString());
    }

    /** Ответ на preflight OPTIONS для CORS. */
    public static NanoHTTPD.Response options() {
        NanoHTTPD.Response response = NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.OK, "text/plain", "");
        addCors(response);
        return response;
    }

    /** Преобразует числовой HTTP-код в {@link NanoHTTPD.Response.IStatus}. */
    private static NanoHTTPD.Response.IStatus statusToIStatus(int status) {
        switch (status) {
            case 201:
                return NanoHTTPD.Response.Status.CREATED;
            case 400:
                return NanoHTTPD.Response.Status.BAD_REQUEST;
            case 404:
                return NanoHTTPD.Response.Status.NOT_FOUND;
            case 409:
                return NanoHTTPD.Response.Status.CONFLICT;
            case 500:
                return NanoHTTPD.Response.Status.INTERNAL_ERROR;
            default:
                return NanoHTTPD.Response.Status.OK;
        }
    }

    /** Добавляет заголовки CORS к ответу. */
    private static void addCors(NanoHTTPD.Response response) {
        response.addHeader("Access-Control-Allow-Origin", "*");
        response.addHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.addHeader("Access-Control-Allow-Headers", "Content-Type");
    }
}
