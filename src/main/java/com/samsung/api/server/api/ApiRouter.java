package com.samsung.api.server.api;

import com.samsung.api.server.ServerConfig;
import com.samsung.api.server.EmailSender;
import com.samsung.api.server.db.Repository;

import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import fi.iki.elonen.NanoHTTPD;

public final class ApiRouter {
    private static final Logger LOG = Logger.getLogger(ApiRouter.class.getName());

    private static final Set<String> VALID_PURPOSES = new HashSet<>(
            Arrays.asList("password_reset", "email_change")
    );
    private static final Random RANDOM = new Random();

    private final Repository repo;

    /** Создаёт маршрутизатор с доступом к репозиторию БД. */
    public ApiRouter(Repository repo) {
        this.repo = repo;
    }

    /** Сопоставляет HTTP-метод и путь с обработчиком API; возвращает JSON-ответ. */
    public NanoHTTPD.Response route(NanoHTTPD.Method method, String uri,
                                    Map<String, String> query, String body) {
        try {
            if (method == NanoHTTPD.Method.OPTIONS) {
                return HttpResponses.options();
            }

            String path = uri;
            int q = path.indexOf('?');
            if (q >= 0) {
                path = path.substring(0, q);
            }
            if (!path.startsWith("/")) {
                path = "/" + path;
            }

            if (path.equals("/health") && method == NanoHTTPD.Method.GET) {
                JSONObject o = new JSONObject();
                o.put("ok", true);
                return HttpResponses.jsonOk(o.toString());
            }

            if (path.equals("/users") && method == NanoHTTPD.Method.POST) {
                return postUsers(body);
            }
            if (path.equals("/users") && method == NanoHTTPD.Method.GET) {
                return getUsers();
            }
            if (path.equals("/users/by-email") && method == NanoHTTPD.Method.GET) {
                return getUserByEmail(query);
            }
            if (path.equals("/users/by-name") && method == NanoHTTPD.Method.GET) {
                return getUserByName(query);
            }

            if (path.startsWith("/users/") && method == NanoHTTPD.Method.GET) {
                String suffix = path.substring("/users/".length());
                if (suffix.endsWith("/uploaded-books-count")) {
                    String idPart = suffix.substring(0, suffix.length() - "/uploaded-books-count".length());
                    return getUserUploadedBooksCount(idPart);
                }
                if (suffix.endsWith("/uploaded-books")) {
                    String idPart = suffix.substring(0, suffix.length() - "/uploaded-books".length());
                    return getUserUploadedBooks(idPart);
                }
                if (suffix.endsWith("/bookmarks")) {
                    String idPart = suffix.substring(0, suffix.length() - "/bookmarks".length());
                    return getUserBookmarks(idPart);
                }
                if (!suffix.contains("/")) {
                    return getUserById(suffix);
                }
            }
            if (path.startsWith("/users/") && method == NanoHTTPD.Method.PUT) {
                String suffix = path.substring("/users/".length());
                if (suffix.endsWith("/bookmarks/sync")) {
                    String idPart = suffix.substring(0, suffix.length() - "/bookmarks/sync".length());
                    return syncUserBookmarks(idPart, body);
                }
                if (!suffix.contains("/")) {
                    return putUser(suffix, body);
                }
            }
            if (path.endsWith("/password") && path.startsWith("/users/")
                    && method == NanoHTTPD.Method.POST) {
                String idPart = path.substring("/users/".length(), path.length() - "/password".length());
                if (!idPart.contains("/")) {
                    return updateUserPassword(idPart, body);
                }
            }
            if (path.endsWith("/icon") && path.startsWith("/users/")
                    && method == NanoHTTPD.Method.POST) {
                String idPart = path.substring("/users/".length(), path.length() - "/icon".length());
                if (!idPart.contains("/")) {
                    return updateUserIcon(idPart, body);
                }
            }
            if (path.endsWith("/name") && path.startsWith("/users/")
                    && method == NanoHTTPD.Method.POST) {
                String idPart = path.substring("/users/".length(), path.length() - "/name".length());
                if (!idPart.contains("/")) {
                    return updateUserName(idPart, body);
                }
            }
            if (path.endsWith("/verify-password") && path.startsWith("/users/")
                    && method == NanoHTTPD.Method.POST) {
                String idPart = path.substring("/users/".length(), path.length() - "/verify-password".length());
                return verifyUserPassword(idPart, body);
            }
            if (path.endsWith("/delete") && path.startsWith("/users/")
                    && method == NanoHTTPD.Method.POST) {
                String idPart = path.substring("/users/".length(), path.length() - "/delete".length());
                return deleteUserAccount(idPart, body);
            }
            if (path.endsWith("/bookmarks/delete-batch") && path.startsWith("/users/")
                    && method == NanoHTTPD.Method.POST) {
                String idPart = path.substring("/users/".length(), path.length() - "/bookmarks/delete-batch".length());
                return deleteUserBookmarksBatch(idPart, body);
            }
            if (path.endsWith("/bookmarks") && path.startsWith("/users/")
                    && method == NanoHTTPD.Method.POST) {
                String idPart = path.substring("/users/".length(), path.length() - "/bookmarks".length());
                if (!idPart.contains("/")) {
                    return upsertUserBookmark(idPart, body);
                }
            }

            if (path.equals("/auth/verification/request") && method == NanoHTTPD.Method.POST) {
                return verificationRequest(body);
            }
            if (path.equals("/auth/verification/verify") && method == NanoHTTPD.Method.POST) {
                return verificationVerify(body);
            }

            if (path.equals("/books") && method == NanoHTTPD.Method.POST) {
                return postBooks(body);
            }
            if (path.equals("/books") && method == NanoHTTPD.Method.GET) {
                return getBooks();
            }
            if (path.equals("/books/popular") && method == NanoHTTPD.Method.GET) {
                return getPopularBooks(query);
            }
            if (path.equals("/books/delete-all") && method == NanoHTTPD.Method.POST) {
                return deleteAllBooks();
            }
            if (path.endsWith("/rating") && path.startsWith("/books/")
                    && method == NanoHTTPD.Method.POST) {
                String idPart = path.substring("/books/".length(), path.length() - "/rating".length());
                if (!idPart.contains("/")) {
                    return postBookRating(idPart, body);
                }
            }
            if (path.startsWith("/books/") && method == NanoHTTPD.Method.GET) {
                String suffix = path.substring("/books/".length());
                if (!suffix.contains("/")) {
                    return getBookById(suffix, query);
                }
            }
            if (path.startsWith("/books/") && method == NanoHTTPD.Method.PUT) {
                String suffix = path.substring("/books/".length());
                if (!suffix.contains("/")) {
                    return putBook(suffix, body);
                }
            }
            if (path.endsWith("/verify-password") && path.startsWith("/books/")
                    && method == NanoHTTPD.Method.POST) {
                String idPart = path.substring("/books/".length(), path.length() - "/verify-password".length());
                return verifyBookPassword(idPart, body);
            }
            if (path.equals("/books/delete-uploaded") && method == NanoHTTPD.Method.POST) {
                return deleteUploadedBook(body);
            }
            if (path.equals("/books/delete-batch") && method == NanoHTTPD.Method.POST) {
                return deleteBooksBatch(body);
            }

            return HttpResponses.jsonError(404, "error", "not found");
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "API error " + method + " " + uri, e);
            try {
                String msg = ServerConfig.isDev() ? e.getMessage() : "server error";
                if (msg == null || msg.isBlank()) {
                    msg = "server error";
                }
                return HttpResponses.jsonError(500, "error", msg);
            } catch (Exception ex) {
                return NanoHTTPD.newFixedLengthResponse(
                        NanoHTTPD.Response.Status.INTERNAL_ERROR,
                        NanoHTTPD.MIME_PLAINTEXT,
                        "server error"
                );
            }
        }
    }

    /** POST /users — регистрация пользователя (email, password, опционально name/icon). */
    private NanoHTTPD.Response postUsers(String body) throws Exception {
        JSONObject json = new JSONObject(body != null ? body : "{}");
        String email = optString(json, "email");
        String password = optString(json, "password");
        if (isBlank(email) || isBlank(password)) {
            return HttpResponses.jsonError(400, "error", "email and password are required");
        }
        String name = optString(json, "name");
        if (!isBlank(name)) {
            UserRow nameTaken = repo.getUserByName(name);
            if (nameTaken != null) {
                return HttpResponses.jsonError(409, "error", "name already exists");
            }
        }
        ParsedIcon icon = IconParser.parseIconFromBody(
                optString(json, "iconBase64"),
                optString(json, "iconMime")
        );
        String passwordHash = PasswordHasher.hash(password);
        try {
            UserRow row = repo.insertUser(email.trim(), passwordHash, name, icon);
            return HttpResponses.json(201, JsonMappers.rowUserToJson(row).toString());
        } catch (Exception e) {
            if (isUniqueViolation(e)) {
                return HttpResponses.jsonError(409, "error", "email already exists");
            }
            return HttpResponses.jsonError(500, "error", "server error");
        }
    }

    /** GET /users — список всех пользователей. */
    private NanoHTTPD.Response getUsers() throws Exception {
        List<UserRow> rows = repo.listUsers();
        return HttpResponses.jsonOk(JsonMappers.usersToJsonArray(rows).toString());
    }

    /** GET /users/by-email?email= — поиск пользователя по email. */
    private NanoHTTPD.Response getUserByEmail(Map<String, String> query) throws Exception {
        String email = query != null ? query.get("email") : null;
        if (isBlank(email)) {
            return HttpResponses.jsonError(400, "error", "query email is required");
        }
        UserRow row = repo.getUserByEmail(email);
        if (row == null) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        return userJsonResponse(row);
    }

    /** GET /users/by-name?name= — поиск пользователя по имени. */
    private NanoHTTPD.Response getUserByName(Map<String, String> query) throws Exception {
        String name = query != null ? query.get("name") : null;
        if (isBlank(name)) {
            return HttpResponses.jsonError(400, "error", "query name is required");
        }
        UserRow row = repo.getUserByName(name);
        if (row == null) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        return userJsonResponse(row);
    }

    /** GET /users/{id} — пользователь по id. */
    private NanoHTTPD.Response getUserById(String idStr) throws Exception {
        Long id = parseId(idStr);
        if (id == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        UserRow row = repo.getUserById(id);
        if (row == null) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        return userJsonResponse(row);
    }

    /** Формирует JSON пользователя; при ошибке маппинга — упрощённый ответ. */
    private NanoHTTPD.Response userJsonResponse(UserRow row) {
        try {
            return HttpResponses.jsonOk(JsonMappers.rowUserToJson(row).toString());
        } catch (Exception e) {
            LOG.log(Level.WARNING, "userJsonResponse fallback for id=" + row.id, e);
            try {
                JSONObject o = new JSONObject();
                o.put("id", row.id);
                o.put("email", row.email != null ? row.email : JSONObject.NULL);
                o.put("name", row.name != null ? row.name : JSONObject.NULL);
                o.put("iconMime", row.iconMime != null ? row.iconMime : JSONObject.NULL);
                o.put("iconBase64", JSONObject.NULL);
                return HttpResponses.jsonOk(o.toString());
            } catch (Exception e2) {
                try {
                    return HttpResponses.jsonError(500, "error", "server error");
                } catch (Exception e3) {
                    return NanoHTTPD.newFixedLengthResponse(
                            NanoHTTPD.Response.Status.INTERNAL_ERROR,
                            "application/json; charset=utf-8",
                            "{\"error\":\"server error\"}");
                }
            }
        }
    }

    /** PUT /users/{id} — обновление email, password, name и/или иконки. */
    private NanoHTTPD.Response putUser(String idStr, String body) throws Exception {
        Long id = parseId(idStr);
        if (id == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.userExists(id)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        JSONObject json = parseJsonObject(body);
        String email = json.has("email") ? optString(json, "email") : null;
        String password = optString(json, "password");
        boolean setName = json.has("name");
        String name = setName ? optString(json, "name") : null;
        boolean updateIcon = json.has("iconBase64");
        ParsedIcon icon = updateIcon
                ? IconParser.parseIconFromBody(optString(json, "iconBase64"), optString(json, "iconMime"))
                : null;

        boolean hasEmail = email != null;
        boolean hasPassword = password != null && !password.isEmpty();
        boolean hasName = setName;
        boolean hasIcon = updateIcon;
        if (!hasEmail && !hasPassword && !hasName && !hasIcon) {
            return HttpResponses.jsonError(400, "error", "nothing to update");
        }

        if (hasName && !isBlank(name)) {
            UserRow nameTaken = repo.getUserByName(name);
            if (nameTaken != null && nameTaken.id != id) {
                return HttpResponses.jsonError(409, "error", "name already exists");
            }
        }

        String passwordHash = hasPassword ? PasswordHasher.hash(password) : null;
        try {
            repo.updateUser(id, hasEmail ? email.trim() : null, passwordHash, name, setName, icon, updateIcon);
        } catch (Exception e) {
            if (isUniqueViolation(e)) {
                return HttpResponses.jsonError(409, "error", "email already exists");
            }
            LOG.log(Level.WARNING, "updateUser failed for id=" + id, e);
            return HttpResponses.jsonError(500, "error", "server error");
        }
        try {
            UserRow row = repo.getUserById(id);
            if (row == null) {
                return HttpResponses.jsonError(404, "error", "user not found");
            }
            return HttpResponses.jsonOk(JsonMappers.rowUserToJson(row).toString());
        } catch (Exception e) {
            LOG.log(Level.WARNING, "putUser response build failed for id=" + id, e);
            JSONObject o = new JSONObject();
            o.put("id", id);
            if (setName && name != null) {
                o.put("name", name);
            }
            o.put("ok", true);
            return HttpResponses.jsonOk(o.toString());
        }
    }

    private static final int MAX_USER_ICON_BYTES = 2 * 1024 * 1024;

    /** POST /users/{id}/name — смена отображаемого имени. */
    private NanoHTTPD.Response updateUserName(String idStr, String body) throws Exception {
        Long id = parseId(idStr);
        if (id == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.userExists(id)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        JSONObject json = parseJsonObject(body);
        String name = optString(json, "name");
        if (isBlank(name)) {
            return HttpResponses.jsonError(400, "error", "name is required");
        }
        String trimmed = name.trim();
        UserRow nameTaken = repo.getUserByName(trimmed);
        if (nameTaken != null && nameTaken.id != id) {
            return HttpResponses.jsonError(409, "error", "name already exists");
        }
        try {
            repo.updateUser(id, null, null, trimmed, true, null, false);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "updateUserName failed for id=" + id, e);
            return HttpResponses.jsonError(500, "error", "server error");
        }
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", trimmed);
        o.put("ok", true);
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /users/{id}/icon — загрузка аватара (base64, до 2 МБ). */
    private NanoHTTPD.Response updateUserIcon(String idStr, String body) throws Exception {
        Long id = parseId(idStr);
        if (id == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.userExists(id)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        JSONObject json = parseJsonObject(body);
        if (!json.has("iconBase64")) {
            return HttpResponses.jsonError(400, "error", "iconBase64 is required");
        }
        ParsedIcon icon;
        try {
            icon = IconParser.parseIconFromBody(optString(json, "iconBase64"), optString(json, "iconMime"));
        } catch (Exception e) {
            return HttpResponses.jsonError(400, "error", "invalid icon data");
        }
        if (icon.data == null || icon.data.length == 0) {
            return HttpResponses.jsonError(400, "error", "invalid icon data");
        }
        if (icon.data.length > MAX_USER_ICON_BYTES) {
            return HttpResponses.jsonError(400, "error", "icon too large");
        }
        try {
            repo.updateUser(id, null, null, null, false, icon, true);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "updateUserIcon failed for id=" + id, e);
            return HttpResponses.jsonError(500, "error", "server error");
        }
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("ok", true);
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /users/{id}/password — установка нового пароля. */
    private NanoHTTPD.Response updateUserPassword(String idStr, String body) throws Exception {
        Long id = parseId(idStr);
        if (id == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.userExists(id)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        JSONObject json = parseJsonObject(body);
        String password = optString(json, "password");
        if (isBlank(password)) {
            return HttpResponses.jsonError(400, "error", "password is required");
        }
        String passwordHash = PasswordHasher.hash(password);
        try {
            repo.updateUser(id, null, passwordHash, null, false, null, false);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "updateUserPassword failed for id=" + id, e);
            return HttpResponses.jsonError(500, "error", "server error");
        }
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("ok", true);
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /users/{id}/verify-password — проверка пароля пользователя. */
    private NanoHTTPD.Response verifyUserPassword(String idStr, String body) throws Exception {
        Long id = parseId(idStr);
        if (id == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        JSONObject json = new JSONObject(body != null ? body : "{}");
        String password = optString(json, "password");
        if (password == null) {
            password = "";
        }
        String hash = repo.getUserPasswordHash(id);
        if (hash == null) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        JSONObject o = new JSONObject();
        o.put("valid", PasswordHasher.verify(password, hash));
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /users/{id}/delete — удаление аккаунта после проверки пароля. */
    private NanoHTTPD.Response deleteUserAccount(String idStr, String body) throws Exception {
        Long id = parseId(idStr);
        if (id == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        JSONObject json = new JSONObject(body != null ? body : "{}");
        String password = optString(json, "password");
        if (password == null) {
            password = "";
        }
        String hash = repo.getUserPasswordHash(id);
        if (hash == null) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        if (!PasswordHasher.verify(password, hash)) {
            return HttpResponses.jsonError(401, "error", "wrong password");
        }
        repo.deleteUserCascade(id);
        JSONObject o = new JSONObject();
        o.put("ok", true);
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /auth/verification/request — отправка 6-значного кода на email. */
    private NanoHTTPD.Response verificationRequest(String body) throws Exception {
        JSONObject json = new JSONObject(body != null ? body : "{}");
        String email = optString(json, "email");
        String purpose = optString(json, "purpose");
        if (isBlank(email) || isBlank(purpose)) {
            return HttpResponses.jsonError(400, "error", "email and purpose are required");
        }
        if (!VALID_PURPOSES.contains(purpose)) {
            return HttpResponses.jsonError(400, "error", "invalid purpose");
        }
        if (repo.getUserIdByEmail(email) == null) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        String code = String.valueOf(100000 + RANDOM.nextInt(900000));
        long expiresAt = System.currentTimeMillis() + 15L * 60L * 1000L;
        repo.upsertVerificationCode(email.trim(), purpose, code, expiresAt);
        // Send code to email (for email_change it must go to the OLD email).
        if (EmailSender.isConfigured()) {
            EmailSender.sendVerificationCode(email.trim(), purpose, code);
        } else if (ServerConfig.isDev()) {
            System.out.println("[DEV] verification code for " + purpose + " to " + email.trim() + ": " + code);
        }
        JSONObject o = new JSONObject();
        o.put("ok", true);
        if (ServerConfig.isDev()) {
            o.put("devCode", code);
        }
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /auth/verification/verify — проверка кода (сброс пароля / смена email). */
    private NanoHTTPD.Response verificationVerify(String body) throws Exception {
        JSONObject json = new JSONObject(body != null ? body : "{}");
        String email = optString(json, "email");
        String purpose = optString(json, "purpose");
        String code = optString(json, "code");
        String newEmail = optString(json, "newEmail");
        if (isBlank(email) || isBlank(purpose) || isBlank(code)) {
            return HttpResponses.jsonError(400, "error", "email, purpose, and code are required");
        }
        if (!VALID_PURPOSES.contains(purpose)) {
            return HttpResponses.jsonError(400, "error", "invalid purpose");
        }
        VerificationCodeEntry stored = repo.getVerificationCode(email, purpose);
        if (stored == null) {
            JSONObject o = new JSONObject();
            o.put("valid", false);
            o.put("error", "no code");
            return HttpResponses.json(400, o.toString());
        }
        if (System.currentTimeMillis() > stored.expiresAt) {
            JSONObject o = new JSONObject();
            o.put("valid", false);
            o.put("error", "code expired");
            return HttpResponses.json(400, o.toString());
        }
        if (!code.trim().equals(stored.code)) {
            JSONObject o = new JSONObject();
            o.put("valid", false);
            o.put("error", "invalid code");
            return HttpResponses.json(400, o.toString());
        }
        Long userId = repo.getUserIdByEmail(email);
        if (userId == null) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        repo.deleteVerificationCode(email, purpose);
        JSONObject o = new JSONObject();
        o.put("valid", true);
        o.put("userId", userId);
        // Optional: for email-change flow clients can pass newEmail and proceed to next step.
        if ("email_change".equals(purpose) && !isBlank(newEmail)) {
            o.put("newEmail", newEmail.trim());
            o.put("nextStep", "confirm_new_email");
        }
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /books — создание книги с метаданными и иконкой. */
    private NanoHTTPD.Response postBooks(String body) throws Exception {
        JSONObject json = parseJsonObject(body);
        String name = optString(json, "name");
        String description = optString(json, "description");
        String text = optString(json, "text");
        long uploadedByUserId = json.optLong("uploadedByUserId", -1);
        if (isBlank(name) || isBlank(description) || uploadedByUserId < 0) {
            return HttpResponses.jsonError(400, "error", "name, description, and uploadedByUserId are required");
        }
        if (!repo.userExists(uploadedByUserId)) {
            return HttpResponses.jsonError(400, "error", "uploadedByUserId must reference an existing user");
        }
        List<String> tags = JsonMappers.tagsArrayFromJson(json, "tags");
        String tagsJson = JsonMappers.tagsToJson(tags);
        String iconPayload = optString(json, "iconBase64");
        if (isBlank(iconPayload)) {
            iconPayload = optString(json, "icon");
        }
        ParsedIcon icon = IconParser.parseIconFromBody(iconPayload, optString(json, "iconMime"));
        BookRow row = repo.insertBook(name, description, text, null, icon, tagsJson, uploadedByUserId);
        return HttpResponses.json(201, JsonMappers.rowBookToJson(row).toString());
    }

    /** GET /books — список книг (id, название, обложка; без текста). */
    private NanoHTTPD.Response getBooks() throws Exception {
        List<BookRow> rows = repo.listBooksSummary();
        return HttpResponses.jsonOk(JsonMappers.booksSummaryToJsonArray(rows).toString());
    }

    /** GET /books/popular?limit= — топ книг по оценкам за последние 24 часа. */
    private NanoHTTPD.Response getPopularBooks(Map<String, String> query) throws Exception {
        int limit = 10;
        if (query != null && query.containsKey("limit")) {
            try {
                limit = Integer.parseInt(query.get("limit").trim());
            } catch (NumberFormatException ignored) {
            }
        }
        if (limit < 1) {
            limit = 10;
        }
        if (limit > 50) {
            limit = 50;
        }
        List<BookRow> rows = repo.listPopularBooksLast24h(limit);
        return HttpResponses.jsonOk(JsonMappers.booksSummaryToJsonArray(rows).toString());
    }

    /** POST /books/delete-all — удаление всех книг и их оценок. */
    private NanoHTTPD.Response deleteAllBooks() throws Exception {
        int deleted = repo.deleteAllBooks();
        JSONObject o = new JSONObject();
        o.put("ok", true);
        o.put("deletedBooks", deleted);
        return HttpResponses.jsonOk(o.toString());
    }

    /** GET /books/{id} без query-параметров. */
    private NanoHTTPD.Response getBookById(String idStr) throws Exception {
        return getBookById(idStr, null);
    }

    /** GET /books/{id}?userId= — книга; при userId добавляется {@code myRating}. */
    private NanoHTTPD.Response getBookById(String idStr, Map<String, String> query) throws Exception {
        Long id = parseId(idStr);
        if (id == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        BookRow row = repo.getBookById(id);
        if (row == null) {
            return HttpResponses.jsonError(404, "error", "book not found");
        }
        JSONObject o = JsonMappers.rowBookToJson(row);
        if (query != null) {
            String userIdStr = query.get("userId");
            Long userId = parseId(userIdStr);
            if (userId != null) {
                Integer my = repo.getUserBookRating(id, userId);
                o.put("myRating", my != null ? my : JSONObject.NULL);
            }
        }
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /books/{id}/rating — оценка книги пользователем (1..10). */
    private NanoHTTPD.Response postBookRating(String bookIdStr, String body) throws Exception {
        Long bookId = parseId(bookIdStr);
        if (bookId == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.bookExists(bookId)) {
            return HttpResponses.jsonError(404, "error", "book not found");
        }
        JSONObject json = new JSONObject(body != null ? body : "{}");
        long userId = json.optLong("userId", -1);
        int rating = json.optInt("rating", -1);
        if (userId < 0 || rating < 1 || rating > 10) {
            return HttpResponses.jsonError(400, "error", "userId and rating(1..10) are required");
        }
        if (!repo.userExists(userId)) {
            return HttpResponses.jsonError(400, "error", "userId must reference an existing user");
        }
        repo.upsertBookRating(bookId, userId, rating);
        BookRow row = repo.getBookById(bookId);
        JSONObject o = JsonMappers.rowBookToJson(row);
        o.put("myRating", rating);
        return HttpResponses.jsonOk(o.toString());
    }

    /** PUT /books/{id} — обновление метаданных, пароля, тегов или иконки книги. */
    private NanoHTTPD.Response putBook(String idStr, String body) throws Exception {
        Long id = parseId(idStr);
        if (id == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.bookExists(id)) {
            return HttpResponses.jsonError(404, "error", "book not found");
        }
        JSONObject json = new JSONObject(body != null ? body : "{}");
        String name = json.has("name") ? optString(json, "name") : null;
        String description = json.has("description") ? optString(json, "description") : null;
        String password = optString(json, "password");
        List<String> tags = json.has("tags") ? JsonMappers.tagsArrayFromJson(json, "tags") : null;
        long uploadedByUserIdOpt = json.optLong("uploadedByUserId", -1);
        Long uploadedByUserId = json.has("uploadedByUserId") ? uploadedByUserIdOpt : null;
        boolean updateIcon = json.has("iconBase64");
        ParsedIcon icon = updateIcon
                ? IconParser.parseIconFromBody(optString(json, "iconBase64"), optString(json, "iconMime"))
                : null;

        boolean hasAny = name != null
                || description != null
                || (password != null && !password.isEmpty())
                || tags != null
                || uploadedByUserId != null
                || updateIcon;
        if (!hasAny) {
            return HttpResponses.jsonError(400, "error", "nothing to update");
        }
        if (uploadedByUserId != null && !repo.userExists(uploadedByUserId)) {
            return HttpResponses.jsonError(400, "error", "uploadedByUserId must reference an existing user");
        }
        String passwordHash = (password != null && !password.isEmpty()) ? PasswordHasher.hash(password) : null;
        String tagsJson = tags != null ? JsonMappers.tagsToJson(tags) : null;
        repo.updateBook(id, name, description, passwordHash, tagsJson, uploadedByUserId, icon, updateIcon);
        BookRow row = repo.getBookById(id);
        return HttpResponses.jsonOk(JsonMappers.rowBookToJson(row).toString());
    }

    /** GET /users/{id}/uploaded-books-count — число загруженных книг. */
    private NanoHTTPD.Response getUserUploadedBooksCount(String userIdStr) throws Exception {
        Long userId = parseId(userIdStr);
        if (userId == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.userExists(userId)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        int count = repo.countBooksByUploader(userId);
        JSONObject o = new JSONObject();
        o.put("count", count);
        o.put("hasBooks", count > 0);
        return HttpResponses.jsonOk(o.toString());
    }

    /** GET /users/{id}/uploaded-books — краткий список книг пользователя. */
    private NanoHTTPD.Response getUserUploadedBooks(String userIdStr) throws Exception {
        Long userId = parseId(userIdStr);
        if (userId == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.userExists(userId)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        List<BookRow> rows = repo.listBooksByUploaderSummary(userId);
        return HttpResponses.jsonOk(JsonMappers.booksSummaryToJsonArray(rows).toString());
    }

    /** GET /users/{id}/bookmarks — закладки с данными книг. */
    private NanoHTTPD.Response getUserBookmarks(String userIdStr) throws Exception {
        Long userId = parseId(userIdStr);
        if (userId == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.userExists(userId)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        List<UserBookmarkRow> rows = repo.listUserBookmarksWithBooks(userId);
        JSONObject o = new JSONObject();
        o.put("bookmarks", JsonMappers.userBookmarksToJsonArray(rows));
        return HttpResponses.jsonOk(o.toString());
    }

    /** PUT /users/{id}/bookmarks/sync — массовая синхронизация закладок с клиента. */
    private NanoHTTPD.Response syncUserBookmarks(String userIdStr, String body) throws Exception {
        Long userId = parseId(userIdStr);
        if (userId == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.userExists(userId)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        JSONObject json = parseJsonObject(body);
        JSONArray arr = json.optJSONArray("bookmarks");
        if (arr == null) {
            return HttpResponses.jsonError(400, "error", "bookmarks array is required");
        }
        List<long[]> entries = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject item = arr.optJSONObject(i);
            if (item == null) {
                continue;
            }
            long bookId = item.optLong("bookId", -1L);
            if (bookId <= 0) {
                continue;
            }
            long lastOpened = item.has("lastOpenedAt") && !item.isNull("lastOpenedAt")
                    ? item.optLong("lastOpenedAt", 0L) : 0L;
            entries.add(new long[]{bookId, lastOpened});
        }
        repo.mergeUserBookmarks(userId, entries);
        List<UserBookmarkRow> rows = repo.listUserBookmarksWithBooks(userId);
        JSONObject o = new JSONObject();
        o.put("bookmarks", JsonMappers.userBookmarksToJsonArray(rows));
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /users/{id}/bookmarks — добавление или обновление одной закладки. */
    private NanoHTTPD.Response upsertUserBookmark(String userIdStr, String body) throws Exception {
        Long userId = parseId(userIdStr);
        if (userId == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.userExists(userId)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        JSONObject json = parseJsonObject(body);
        long bookId = json.optLong("bookId", -1L);
        if (bookId <= 0) {
            return HttpResponses.jsonError(400, "error", "bookId is required");
        }
        Long lastOpened = null;
        if (json.has("lastOpenedAt") && !json.isNull("lastOpenedAt")) {
            lastOpened = json.optLong("lastOpenedAt", 0L);
        }
        try {
            repo.upsertUserBookmark(userId, bookId, lastOpened);
        } catch (SQLException e) {
            if ("book not found".equals(e.getMessage())) {
                return HttpResponses.jsonError(404, "error", "book not found");
            }
            throw e;
        }
        JSONObject o = new JSONObject();
        o.put("ok", true);
        o.put("bookId", bookId);
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /users/{id}/bookmarks/delete-batch — удаление закладок по списку bookIds. */
    private NanoHTTPD.Response deleteUserBookmarksBatch(String userIdStr, String body) throws Exception {
        Long userId = parseId(userIdStr);
        if (userId == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        if (!repo.userExists(userId)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        JSONObject json = parseJsonObject(body);
        JSONArray bookIdsArr = json.optJSONArray("bookIds");
        if (bookIdsArr == null || bookIdsArr.length() == 0) {
            return HttpResponses.jsonError(400, "error", "bookIds are required");
        }
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < bookIdsArr.length(); i++) {
            long id = bookIdsArr.optLong(i, -1L);
            if (id > 0) {
                bookIds.add(id);
            }
        }
        if (bookIds.isEmpty()) {
            return HttpResponses.jsonError(400, "error", "bookIds are required");
        }
        int deleted = repo.deleteUserBookmarksBatch(userId, bookIds);
        JSONObject o = new JSONObject();
        o.put("ok", true);
        o.put("deletedCount", deleted);
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /books/delete-batch — удаление своих книг по паролю и списку id. */
    private NanoHTTPD.Response deleteBooksBatch(String body) throws Exception {
        JSONObject json = parseJsonObject(body);
        long userId = json.optLong("userId", -1);
        String password = optString(json, "password");
        JSONArray bookIdsArr = json.optJSONArray("bookIds");
        if (userId < 0 || isBlank(password) || bookIdsArr == null || bookIdsArr.length() == 0) {
            return HttpResponses.jsonError(400, "error", "userId, password and bookIds are required");
        }
        if (!repo.userExists(userId)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        String hash = repo.getUserPasswordHash(userId);
        if (hash == null || hash.isEmpty() || !PasswordHasher.verify(password, hash)) {
            return HttpResponses.jsonError(401, "error", "wrong_password");
        }
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < bookIdsArr.length(); i++) {
            long id = bookIdsArr.optLong(i, -1);
            if (id > 0) {
                bookIds.add(id);
            }
        }
        if (bookIds.isEmpty()) {
            return HttpResponses.jsonError(400, "error", "bookIds are required");
        }
        int deleted = repo.deleteBooksByIdsForUser(userId, bookIds);
        JSONObject o = new JSONObject();
        o.put("ok", true);
        o.put("deletedCount", deleted);
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /books/delete-uploaded — удаление одной книги по имени и паролю книги. */
    private NanoHTTPD.Response deleteUploadedBook(String body) throws Exception {
        JSONObject json = parseJsonObject(body);
        long userId = json.optLong("userId", -1);
        String name = optString(json, "name");
        String password = optString(json, "password");
        if (userId < 0 || isBlank(name) || password == null) {
            return HttpResponses.jsonError(400, "error", "userId, name and password are required");
        }
        if (!repo.userExists(userId)) {
            return HttpResponses.jsonError(404, "error", "user not found");
        }
        Long bookId = repo.findBookIdByNameAndUploader(name.trim(), userId);
        if (bookId == null) {
            return HttpResponses.jsonError(404, "error", "book_not_found_for_user");
        }
        String hash = repo.getBookPasswordHash(bookId);
        if (hash == null || hash.isEmpty() || !PasswordHasher.verify(password, hash)) {
            return HttpResponses.jsonError(403, "error", "wrong_password");
        }
        if (!repo.deleteBookById(bookId)) {
            return HttpResponses.jsonError(500, "error", "delete failed");
        }
        JSONObject o = new JSONObject();
        o.put("ok", true);
        o.put("deletedBookId", bookId);
        return HttpResponses.jsonOk(o.toString());
    }

    /** POST /books/{id}/verify-password — проверка пароля защищённой книги. */
    private NanoHTTPD.Response verifyBookPassword(String idStr, String body) throws Exception {
        Long id = parseId(idStr);
        if (id == null) {
            return HttpResponses.jsonError(400, "error", "invalid id");
        }
        JSONObject json = new JSONObject(body != null ? body : "{}");
        String password = optString(json, "password");
        if (password == null) {
            password = "";
        }
        String hash = repo.getBookPasswordHash(id);
        if (hash == null) {
            return HttpResponses.jsonError(404, "error", "book not found");
        }
        JSONObject o = new JSONObject();
        boolean valid = !hash.isEmpty() && PasswordHasher.verify(password, hash);
        o.put("valid", valid);
        return HttpResponses.jsonOk(o.toString());
    }

    /** Парсит строковый id в {@link Long}; при ошибке — {@code null}. */
    private static Long parseId(String idStr) {
        try {
            return Long.parseLong(idStr);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Безопасно читает строковое поле JSON или {@code null}. */
    private static String optString(JSONObject json, String key) {
        if (!json.has(key) || json.isNull(key)) {
            return null;
        }
        return json.optString(key, null);
    }

    /** Проверяет, что строка пустая или только пробелы. */
    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** Определяет нарушение UNIQUE-ограничения SQLite по тексту исключения. */
    private static boolean isUniqueViolation(Exception e) {
        String msg = e.getMessage();
        if (msg == null) {
            return false;
        }
        return msg.contains("UNIQUE") || msg.contains("unique constraint") || msg.contains("2067");
    }

    /**
     * Accepts either a JSON object body ({@code {"a":1}}) or a JSON-encoded string containing an
     * object ({@code "{\"a\":1}"}). This makes the API tolerant to clients that double-encode JSON.
     */
    private static JSONObject parseJsonObject(String body) throws Exception {
        String s = body != null ? body.trim() : "";
        if (s.isEmpty()) {
            return new JSONObject();
        }
        Object v = new JSONTokener(s).nextValue();
        if (v instanceof JSONObject) {
            return (JSONObject) v;
        }
        if (v instanceof String) {
            String inner = ((String) v).trim();
            if (inner.isEmpty()) {
                return new JSONObject();
            }
            return new JSONObject(inner);
        }
        // For non-object JSON (numbers/arrays/etc.) treat as empty to avoid 500s.
        return new JSONObject();
    }
}
