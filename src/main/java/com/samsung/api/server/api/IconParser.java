package com.samsung.api.server.api;

import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class IconParser {
    private static final Pattern DATA_URL_REGEX = Pattern.compile("^data:([^;]+);base64,(.+)$");

    /** Запрет создания экземпляров. */
    private IconParser() {
    }

    /** Декодирует иконку из data URL или raw base64 с указанным MIME. */
    public static ParsedIcon parseIconFromBody(String iconBase64, String iconMime) {
        if (iconBase64 == null || iconBase64.trim().isEmpty()) {
            return new ParsedIcon(null, null);
        }
        Matcher match = DATA_URL_REGEX.matcher(iconBase64.trim());
        if (match.matches()) {
            String mime = match.group(1);
            byte[] data = Base64.getDecoder().decode(match.group(2));
            return new ParsedIcon(mime, data);
        }
        String mime = (iconMime != null && !iconMime.isEmpty()) ? iconMime : "application/octet-stream";
        byte[] data = Base64.getDecoder().decode(iconBase64);
        return new ParsedIcon(mime, data);
    }

    /** Кодирует бинарные данные иконки в строку {@code data:mime;base64,...}. */
    public static String toDataUrl(String mime, byte[] data) {
        if (mime == null || mime.isEmpty() || data == null || data.length == 0) {
            return null;
        }
        String b64 = Base64.getEncoder().encodeToString(data);
        return "data:" + mime + ";base64," + b64;
    }
}
