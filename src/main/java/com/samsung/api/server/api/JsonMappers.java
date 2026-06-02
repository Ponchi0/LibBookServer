package com.samsung.api.server.api;

import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class JsonMappers {
    /** Запрет создания экземпляров. */
    private JsonMappers() {
    }

    /** Преобразует пользователя в JSON для API (с data URL иконки). */
    public static JSONObject rowUserToJson(UserRow row) throws Exception {
        if (row == null) {
            return null;
        }
        JSONObject o = new JSONObject();
        o.put("id", row.id);
        o.put("email", row.email);
        o.put("name", row.name);
        o.put("iconMime", row.iconMime);
        o.put("iconBase64", IconParser.toDataUrl(row.iconMime, row.iconData));
        return o;
    }

    /** Краткий JSON книги: id, название, обложка (для каталога и списков). */
    public static JSONObject rowBookSummaryToJson(BookRow row) throws Exception {
        if (row == null) {
            return null;
        }
        JSONObject o = new JSONObject();
        o.put("id", row.id);
        o.put("name", row.name);
        o.put("iconMime", row.iconMime);
        o.put("iconBase64", IconParser.toDataUrl(row.iconMime, row.iconData));
        return o;
    }

    /** Массив кратких JSON-представлений книг. */
    public static JSONArray booksSummaryToJsonArray(List<BookRow> rows) throws Exception {
        JSONArray arr = new JSONArray();
        if (rows != null) {
            for (BookRow row : rows) {
                arr.put(rowBookSummaryToJson(row));
            }
        }
        return arr;
    }

    /** Полный JSON книги: описание, текст, теги, рейтинги, иконка. */
    public static JSONObject rowBookToJson(BookRow row) throws Exception {
        if (row == null) {
            return null;
        }
        JSONObject o = new JSONObject();
        o.put("id", row.id);
        o.put("name", row.name);
        o.put("description", row.description != null ? row.description : JSONObject.NULL);
        o.put("text", row.text != null ? row.text : JSONObject.NULL);
        JSONArray allRatingsArr = new JSONArray();
        for (int r : row.allRatings) {
            allRatingsArr.put(r);
        }
        o.put("allRatings", allRatingsArr);
        o.put("ratings", allRatingsArr);
        o.put("avgRating", row.ratingsCount > 0 ? row.avgRating : JSONObject.NULL);
        o.put("ratingsCount", row.ratingsCount);
        o.put("tags", new JSONArray(parseTags(row.tags)));
        o.put("uploadedByUserId", row.uploadedByUserId);
        o.put("uploaderEmail", row.uploaderEmail);
        o.put("iconMime", row.iconMime);
        o.put("iconBase64", IconParser.toDataUrl(row.iconMime, row.iconData));
        return o;
    }

    /** Парсит JSON-массив тегов; при ошибке возвращает пустой список. */
    public static List<String> parseTags(String tagsJson) {
        try {
            JSONArray arr = new JSONArray(tagsJson);
            List<String> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                out.add(arr.getString(i));
            }
            return out;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** Парсит JSON-массив оценок; при ошибке возвращает пустой список. */
    public static List<Integer> parseRatings(String ratingsJson) {
        if (ratingsJson == null || ratingsJson.isBlank()) {
            return new ArrayList<>();
        }
        try {
            JSONArray arr = new JSONArray(ratingsJson.trim());
            List<Integer> out = new ArrayList<>(arr.length());
            for (int i = 0; i < arr.length(); i++) {
                out.add(arr.getInt(i));
            }
            return out;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** Сериализует список оценок в JSON-массив. */
    public static String ratingsToJson(List<Integer> ratings) throws Exception {
        JSONArray arr = new JSONArray();
        if (ratings != null) {
            for (Integer r : ratings) {
                if (r != null) {
                    arr.put(r);
                }
            }
        }
        return arr.toString();
    }

    /** Вычисляет среднее арифметическое ненулевых оценок. */
    public static Double averageRating(List<Integer> ratings) {
        if (ratings == null || ratings.isEmpty()) {
            return null;
        }
        long sum = 0;
        int n = 0;
        for (Integer r : ratings) {
            if (r != null) {
                sum += r;
                n++;
            }
        }
        if (n == 0) {
            return null;
        }
        return (double) sum / n;
    }

    /** Сериализует список тегов в JSON-массив. */
    public static String tagsToJson(List<String> tags) throws Exception {
        JSONArray arr = new JSONArray();
        if (tags != null) {
            for (String t : tags) {
                arr.put(t);
            }
        }
        return arr.toString();
    }

    /** Читает строку пользователя из {@link ResultSet}. */
    public static UserRow mapUser(ResultSet rs) throws SQLException {
        byte[] iconData = rs.getBytes("icon_data");
        if (rs.wasNull()) {
            iconData = null;
        }
        return new UserRow(
                rs.getLong("id"),
                rs.getString("email"),
                getStringOrNull(rs, "name"),
                getStringOrNull(rs, "icon_mime"),
                iconData
        );
    }

    /** Читает краткую строку книги без {@code text} и {@code description}. */
    public static BookRow mapBookSummary(ResultSet rs) throws SQLException {
        byte[] iconData = rs.getBytes("icon_data");
        if (rs.wasNull()) {
            iconData = null;
        }
        float avgRating = 0f;
        try {
            avgRating = rs.getFloat("avg_rating");
            if (rs.wasNull()) {
                avgRating = 0f;
            }
        } catch (SQLException ignored) {
        }
        int count = 0;
        try {
            count = rs.getInt("ratings_count");
            if (rs.wasNull()) {
                count = 0;
            }
        } catch (SQLException ignored) {
        }
        return new BookRow(
                rs.getLong("id"),
                rs.getString("name"),
                null,
                null,
                List.of(),
                avgRating,
                count,
                getStringOrNull(rs, "icon_mime"),
                iconData,
                getStringOrNull(rs, "tags"),
                rs.getLong("uploaded_by_user_id"),
                getStringOrNull(rs, "uploader_email")
        );
    }

    /** Читает строку книги из {@link ResultSet} (с join загрузчика). */
    public static BookRow mapBook(ResultSet rs) throws SQLException {
        byte[] iconData = rs.getBytes("icon_data");
        if (rs.wasNull()) {
            iconData = null;
        }
        String allRatingsJson = getStringOrNull(rs, "all_ratings");
        if (allRatingsJson == null) {
            allRatingsJson = getStringOrNull(rs, "ratings");
        }
        List<Integer> allRatings = parseRatings(allRatingsJson);
        float avgRating = 0f;
        try {
            avgRating = rs.getFloat("avg_rating");
            if (rs.wasNull()) {
                avgRating = 0f;
            }
        } catch (SQLException ignored) {
            Double computed = averageRating(allRatings);
            avgRating = computed != null ? computed.floatValue() : 0f;
        }
        int count = allRatings.size();
        try {
            int fromJoin = rs.getInt("ratings_count");
            if (!rs.wasNull() && fromJoin > count) {
                count = fromJoin;
            }
        } catch (SQLException ignored) {
        }
        return new BookRow(
                rs.getLong("id"),
                rs.getString("name"),
                getStringOrNull(rs, "description"),
                getStringOrNull(rs, "text"),
                allRatings,
                avgRating,
                count,
                getStringOrNull(rs, "icon_mime"),
                iconData,
                rs.getString("tags"),
                rs.getLong("uploaded_by_user_id"),
                getStringOrNull(rs, "uploader_email")
        );
    }

    /** Возвращает строку колонки или {@code null}, если значение SQL NULL. */
    private static String getStringOrNull(ResultSet rs, String column) throws SQLException {
        String v = rs.getString(column);
        if (rs.wasNull()) {
            return null;
        }
        return v;
    }

    /** Извлекает массив тегов из поля JSON-тела запроса. */
    public static List<String> tagsArrayFromJson(JSONObject body, String key) throws Exception {
        if (!body.has(key)) {
            return null;
        }
        Object el = body.get(key);
        if (el == JSONObject.NULL) {
            return new ArrayList<>();
        }
        if (!(el instanceof JSONArray)) {
            return new ArrayList<>();
        }
        JSONArray arr = (JSONArray) el;
        List<String> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            Object item = arr.get(i);
            if (item != null && item != JSONObject.NULL) {
                out.add(String.valueOf(item));
            }
        }
        return out;
    }

    /** Массив JSON-пользователей. */
    public static JSONArray usersToJsonArray(List<UserRow> rows) throws Exception {
        JSONArray arr = new JSONArray();
        for (UserRow row : rows) {
            JSONObject o = rowUserToJson(row);
            if (o != null) {
                arr.put(o);
            }
        }
        return arr;
    }

    /** Массив полных JSON-книг. */
    public static JSONArray booksToJsonArray(List<BookRow> rows) throws Exception {
        JSONArray arr = new JSONArray();
        for (BookRow row : rows) {
            JSONObject o = rowBookToJson(row);
            if (o != null) {
                arr.put(o);
            }
        }
        return arr;
    }

    /** Преобразует закладку с данными книги в JSON. */
    public static JSONObject userBookmarkToJson(UserBookmarkRow row) throws Exception {
        if (row == null) {
            return null;
        }
        JSONObject o = new JSONObject();
        o.put("bookId", row.bookId);
        o.put("lastOpenedAt", row.lastOpenedAt != null ? row.lastOpenedAt : JSONObject.NULL);
        o.put("name", row.name != null ? row.name : JSONObject.NULL);
        o.put("iconMime", row.iconMime);
        o.put("iconBase64", IconParser.toDataUrl(row.iconMime, row.iconData));
        return o;
    }

    /** Массив JSON-закладок пользователя. */
    public static JSONArray userBookmarksToJsonArray(List<UserBookmarkRow> rows) throws Exception {
        JSONArray arr = new JSONArray();
        if (rows != null) {
            for (UserBookmarkRow row : rows) {
                JSONObject o = userBookmarkToJson(row);
                if (o != null) {
                    arr.put(o);
                }
            }
        }
        return arr;
    }
}
