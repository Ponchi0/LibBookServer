package com.samsung.api.server.db;

import com.samsung.api.server.api.BookRow;
import com.samsung.api.server.api.JsonMappers;
import com.samsung.api.server.api.ParsedIcon;
import com.samsung.api.server.api.UserBookmarkRow;
import com.samsung.api.server.api.UserRow;
import com.samsung.api.server.api.VerificationCodeEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public final class Repository {
    private final AppDatabase database;

    /** Связывает репозиторий с экземпляром базы данных. */
    public Repository(AppDatabase database) {
        this.database = database;
    }

    /** Вставляет нового пользователя и возвращает созданную строку. */
    public UserRow insertUser(String email, String passwordHash, String name, ParsedIcon icon) throws SQLException {
        String sql = "INSERT INTO users (email, password_hash, name, icon_mime, icon_data) VALUES (?,?,?,?,?)";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, email);
            ps.setString(2, passwordHash);
            ps.setString(3, name);
            ps.setString(4, icon.mime);
            ps.setBytes(5, icon.data);
            int rows = ps.executeUpdate();
            if (rows == 0) {
                throw new SQLException("insert failed");
            }
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("insert failed");
                }
                return getUserById(keys.getLong(1));
            }
        }
    }

    /** Возвращает всех пользователей, отсортированных по id. */
    public List<UserRow> listUsers() throws SQLException {
        return queryUsers(null, null);
    }

    /** Находит пользователя по id или {@code null}. */
    public UserRow getUserById(long id) throws SQLException {
        List<UserRow> rows = queryUsers("id = ?", new Object[]{id});
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Находит пользователя по email (без учёта регистра). */
    public UserRow getUserByEmail(String email) throws SQLException {
        List<UserRow> rows = queryUsers("lower(email) = lower(?)", new Object[]{email.trim()});
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Находит пользователя по имени (trim, без учёта регистра). */
    public UserRow getUserByName(String name) throws SQLException {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        List<UserRow> rows = queryUsers(
                "name IS NOT NULL AND lower(trim(name)) = lower(trim(?))",
                new Object[]{name.trim()}
        );
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Возвращает id пользователя по email или {@code null}. */
    public Long getUserIdByEmail(String email) throws SQLException {
        String sql = "SELECT id FROM users WHERE lower(email) = lower(?)";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
                return null;
            }
        }
    }

    /** Возвращает BCrypt-хеш пароля пользователя. */
    public String getUserPasswordHash(long id) throws SQLException {
        String sql = "SELECT password_hash FROM users WHERE id = ?";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString(1);
                }
                return null;
            }
        }
    }

    /** Проверяет существование пользователя с данным id. */
    public boolean userExists(long id) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE id = ?";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Частично обновляет поля пользователя (только ненулевые/включённые флаги). */
    public void updateUser(long id, String email, String passwordHash, String name,
                           boolean setName, ParsedIcon icon, boolean updateIcon) throws SQLException {
        StringBuilder sql = new StringBuilder("UPDATE users SET ");
        List<Object> params = new ArrayList<>();
        List<String> sets = new ArrayList<>();
        if (email != null) {
            sets.add("email = ?");
            params.add(email);
        }
        if (passwordHash != null) {
            sets.add("password_hash = ?");
            params.add(passwordHash);
        }
        if (setName) {
            sets.add("name = ?");
            params.add(name);
        }
        if (updateIcon) {
            sets.add("icon_mime = ?");
            params.add(icon != null ? icon.mime : null);
            sets.add("icon_data = ?");
            params.add(icon != null ? icon.data : null);
        }
        if (sets.isEmpty()) {
            return;
        }
        sql.append(String.join(", ", sets)).append(" WHERE id = ?");
        params.add(id);
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            ps.executeUpdate();
        }
    }

    /** Вставляет книгу и возвращает полную строку с данными загрузчика. */
    public BookRow insertBook(String name, String description, String text, String passwordHash, ParsedIcon icon,
                              String tagsJson, long uploadedByUserId) throws SQLException {
        String sql = "INSERT INTO books (name, description, text, password_hash, icon_mime, icon_data, tags, uploaded_by_user_id) " +
                "VALUES (?,?,?,?,?,?,?,?)";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, description);
            ps.setString(3, text);
            ps.setString(4, passwordHash != null ? passwordHash : "");
            ps.setString(5, icon.mime);
            ps.setBytes(6, icon.data);
            ps.setString(7, tagsJson);
            ps.setLong(8, uploadedByUserId);
            int rows = ps.executeUpdate();
            if (rows == 0) {
                throw new SQLException("insert failed");
            }
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("insert failed");
                }
                return getBookById(keys.getLong(1));
            }
        }
    }

    /** Список всех книг с email загрузчика. */
    public List<BookRow> listBooks() throws SQLException {
        return queryBooks(null, null);
    }

    /** Список книг для каталога: без колонок {@code text} и {@code description}. */
    public List<BookRow> listBooksSummary() throws SQLException {
        return queryBooksSummary(null, null);
    }

    /** Книга по id или {@code null}. */
    public BookRow getBookById(long id) throws SQLException {
        List<BookRow> rows = queryBooks("b.id = ?", new Object[]{id});
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Количество книг, загруженных пользователем. */
    public int countBooksByUploader(long userId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM books WHERE uploaded_by_user_id = ?";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Книги, загруженные указанным пользователем. */
    public List<BookRow> listBooksByUploader(long userId) throws SQLException {
        return queryBooks("b.uploaded_by_user_id = ?", new Object[]{userId});
    }

    /** Краткий список книг пользователя (без текста). */
    public List<BookRow> listBooksByUploaderSummary(long userId) throws SQLException {
        return queryBooksSummary("b.uploaded_by_user_id = ?", new Object[]{userId});
    }

    /** {@code true}, если книга принадлежит указанному загрузчику. */
    public boolean bookOwnedByUploader(long bookId, long userId) throws SQLException {
        String sql = "SELECT 1 FROM books WHERE id = ? AND uploaded_by_user_id = ?";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, bookId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Удаляет книги из списка, если они загружены данным пользователем. */
    public int deleteBooksByIdsForUser(long userId, List<Long> bookIds) throws SQLException {
        if (bookIds == null || bookIds.isEmpty()) {
            return 0;
        }
        int deleted = 0;
        for (Long bookId : bookIds) {
            if (bookId == null || bookId <= 0) {
                continue;
            }
            if (bookOwnedByUploader(bookId, userId) && deleteBookById(bookId)) {
                deleted++;
            }
        }
        return deleted;
    }

    /** Id книги по имени и id загрузчика (без учёта регистра имени). */
    public Long findBookIdByNameAndUploader(String name, long userId) throws SQLException {
        String sql = "SELECT id FROM books WHERE uploaded_by_user_id = ? AND lower(trim(name)) = lower(trim(?))";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setString(2, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
                return null;
            }
        }
    }

    /** Удаляет оценки и саму книгу в одной транзакции. */
    public boolean deleteBookById(long bookId) throws SQLException {
        try (Connection conn = database.connect()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psRatings = conn.prepareStatement("DELETE FROM book_ratings WHERE book_id = ?");
                 PreparedStatement psBook = conn.prepareStatement("DELETE FROM books WHERE id = ?")) {
                psRatings.setLong(1, bookId);
                psRatings.executeUpdate();
                psBook.setLong(1, bookId);
                int deleted = psBook.executeUpdate();
                conn.commit();
                return deleted > 0;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    /** Проверяет существование книги с данным id. */
    public boolean bookExists(long id) throws SQLException {
        String sql = "SELECT 1 FROM books WHERE id = ?";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Возвращает хеш пароля книги (может быть пустым). */
    public String getBookPasswordHash(long id) throws SQLException {
        String sql = "SELECT password_hash FROM books WHERE id = ?";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString(1);
                }
                return null;
            }
        }
    }

    /** Частично обновляет поля книги. */
    public void updateBook(long id, String name, String description, String passwordHash, String tagsJson,
                           Long uploadedByUserId, ParsedIcon icon, boolean updateIcon) throws SQLException {
        List<String> sets = new ArrayList<>();
        List<Object> params = new ArrayList<>();
        if (name != null) {
            sets.add("name = ?");
            params.add(name);
        }
        if (description != null) {
            sets.add("description = ?");
            params.add(description);
        }
        if (passwordHash != null) {
            sets.add("password_hash = ?");
            params.add(passwordHash);
        }
        if (tagsJson != null) {
            sets.add("tags = ?");
            params.add(tagsJson);
        }
        if (uploadedByUserId != null) {
            sets.add("uploaded_by_user_id = ?");
            params.add(uploadedByUserId);
        }
        if (updateIcon) {
            sets.add("icon_mime = ?");
            params.add(icon != null ? icon.mime : null);
            sets.add("icon_data = ?");
            params.add(icon != null ? icon.data : null);
        }
        if (sets.isEmpty()) {
            return;
        }
        String sql = "UPDATE books SET " + String.join(", ", sets) + " WHERE id = ?";
        params.add(id);
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            ps.executeUpdate();
        }
    }

    /** Сохраняет или перезаписывает код подтверждения для email и цели. */
    public void upsertVerificationCode(String email, String purpose, String code, long expiresAt) throws SQLException {
        String sql = "INSERT INTO verification_codes (email, purpose, code, expires_at) VALUES (?,?,?,?) " +
                "ON CONFLICT(email, purpose) DO UPDATE SET " +
                "code = excluded.code, expires_at = excluded.expires_at";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, purpose);
            ps.setString(3, code);
            ps.setLong(4, expiresAt);
            ps.executeUpdate();
        }
    }

    /** Читает активный код подтверждения или {@code null}. */
    public VerificationCodeEntry getVerificationCode(String email, String purpose) throws SQLException {
        String sql = "SELECT code, expires_at FROM verification_codes " +
                "WHERE lower(email) = lower(?) AND purpose = ?";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            ps.setString(2, purpose);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new VerificationCodeEntry(rs.getString(1), rs.getLong(2));
            }
        }
    }

    /** Удаляет код подтверждения после успешной проверки. */
    public void deleteVerificationCode(String email, String purpose) throws SQLException {
        String sql = "DELETE FROM verification_codes WHERE lower(email) = lower(?) AND purpose = ?";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            ps.setString(2, purpose);
            ps.executeUpdate();
        }
    }

    /** Внутренний SELECT пользователей с опциональным WHERE. */
    private List<UserRow> queryUsers(String where, Object[] args) throws SQLException {
        String sql = "SELECT id, email, name, icon_mime, icon_data FROM users";
        if (where != null) {
            sql += " WHERE " + where;
        }
        sql += " ORDER BY id";
        List<UserRow> out = new ArrayList<>();
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (args != null) {
                bindParams(ps, List.of(args));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(JsonMappers.mapUser(rs));
                }
            }
        }
        return out;
    }

    /** SELECT книг для списков: без {@code text} и {@code description}. */
    private List<BookRow> queryBooksSummary(String where, Object[] args) throws SQLException {
        String sql = "SELECT b.id, b.name, b.avg_rating, b.icon_mime, b.icon_data, b.tags, b.uploaded_by_user_id, " +
                "u.email AS uploader_email, r.ratings_count " +
                "FROM books b " +
                "JOIN users u ON u.id = b.uploaded_by_user_id " +
                "LEFT JOIN (" +
                "  SELECT book_id, COUNT(*) AS ratings_count " +
                "  FROM book_ratings GROUP BY book_id" +
                ") r ON r.book_id = b.id ";
        if (where != null) {
            sql += "WHERE " + where + " ";
        }
        sql += "ORDER BY b.id";
        List<BookRow> out = new ArrayList<>();
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (args != null) {
                bindParams(ps, List.of(args));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(JsonMappers.mapBookSummary(rs));
                }
            }
        }
        return out;
    }

    /** Внутренний SELECT книг с join загрузчика и счётчиком оценок. */
    private List<BookRow> queryBooks(String where, Object[] args) throws SQLException {
        String sql = "SELECT b.id, b.name, b.description, b.text, b.all_ratings, b.avg_rating, b.icon_mime, b.icon_data, b.tags, b.uploaded_by_user_id, " +
                "u.email AS uploader_email, r.ratings_count " +
                "FROM books b " +
                "JOIN users u ON u.id = b.uploaded_by_user_id " +
                "LEFT JOIN (" +
                "  SELECT book_id, COUNT(*) AS ratings_count " +
                "  FROM book_ratings GROUP BY book_id" +
                ") r ON r.book_id = b.id ";
        if (where != null) {
            sql += "WHERE " + where + " ";
        }
        sql += "ORDER BY b.id";
        List<BookRow> out = new ArrayList<>();
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (args != null) {
                bindParams(ps, List.of(args));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(JsonMappers.mapBook(rs));
                }
            }
        }
        return out;
    }

    /** Оценка пользователя для книги (1..10) или {@code null}. */
    public Integer getUserBookRating(long bookId, long userId) throws SQLException {
        String sql = "SELECT rating FROM book_ratings WHERE book_id = ? AND user_id = ?";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, bookId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                int r = rs.getInt(1);
                return rs.wasNull() ? null : r;
            }
        }
    }

    /** Создаёт/обновляет оценку пользователя для книги (1..10). */
    public void upsertBookRating(long bookId, long userId, int rating) throws SQLException {
        if (rating < 1) rating = 1;
        if (rating > 10) rating = 10;
        String sql = "INSERT INTO book_ratings (book_id, user_id, rating, rated_at) VALUES (?,?,?,?) " +
                "ON CONFLICT(book_id, user_id) DO UPDATE SET rating = excluded.rating, rated_at = excluded.rated_at";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, bookId);
            ps.setLong(2, userId);
            ps.setInt(3, rating);
            ps.setLong(4, System.currentTimeMillis());
            ps.executeUpdate();
        }
        refreshBookRating(bookId);
    }

    /** Синхронизирует all_ratings и avg_rating из book_ratings. */
    private void refreshBookRating(long bookId) throws SQLException {
        List<Integer> ratings = listBookRatingValues(bookId);
        String json;
        try {
            json = JsonMappers.ratingsToJson(ratings);
        } catch (Exception e) {
            throw new SQLException("all_ratings json failed", e);
        }
        float avg = 0f;
        Double computed = JsonMappers.averageRating(ratings);
        if (computed != null) {
            avg = computed.floatValue();
        }
        String sql = "UPDATE books SET all_ratings = ?, avg_rating = ? WHERE id = ?";
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, json);
            ps.setFloat(2, avg);
            ps.setLong(3, bookId);
            ps.executeUpdate();
        }
    }

    /** 10 самых популярных книг за последние 24 ч (макс. оценка за период). */
    public List<BookRow> listPopularBooksLast24h(int limit) throws SQLException {
        long since = System.currentTimeMillis() - 24L * 60L * 60L * 1000L;
        int lim = limit > 0 ? limit : 10;
        String sql = "SELECT b.id, b.name, b.avg_rating, b.icon_mime, b.icon_data, b.tags, b.uploaded_by_user_id, " +
                "u.email AS uploader_email, r.ratings_count " +
                "FROM books b " +
                "JOIN users u ON u.id = b.uploaded_by_user_id " +
                "INNER JOIN (" +
                "  SELECT book_id, MAX(rating) AS peak_rating, MAX(rated_at) AS last_rated " +
                "  FROM book_ratings WHERE rated_at >= ? GROUP BY book_id" +
                ") pop ON pop.book_id = b.id " +
                "LEFT JOIN (" +
                "  SELECT book_id, COUNT(*) AS ratings_count FROM book_ratings GROUP BY book_id" +
                ") r ON r.book_id = b.id " +
                "ORDER BY pop.peak_rating DESC, pop.last_rated DESC LIMIT ?";
        List<BookRow> out = new ArrayList<>();
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, since);
            ps.setInt(2, lim);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(JsonMappers.mapBookSummary(rs));
                }
            }
        }
        return out;
    }

    /** Все оценки книги из {@code book_ratings}, по времени. */
    private List<Integer> listBookRatingValues(long bookId) throws SQLException {
        String sql = "SELECT rating FROM book_ratings WHERE book_id = ? ORDER BY rated_at";
        List<Integer> out = new ArrayList<>();
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, bookId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(rs.getInt(1));
                }
            }
        }
        return out;
    }

    /** Закладки пользователя с названием, текстом и иконкой книги. */
    public List<UserBookmarkRow> listUserBookmarksWithBooks(long userId) throws SQLException {
        String sql = "SELECT ub.book_id, ub.last_opened_at, b.name, b.icon_mime, b.icon_data " +
                "FROM user_bookmarks ub " +
                "INNER JOIN books b ON b.id = ub.book_id " +
                "WHERE ub.user_id = ? " +
                "ORDER BY CASE WHEN ub.last_opened_at IS NULL THEN 1 ELSE 0 END, ub.last_opened_at ASC";
        List<UserBookmarkRow> out = new ArrayList<>();
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapUserBookmark(rs));
                }
            }
        }
        return out;
    }

    /** Сливает закладки: для каждой книги берётся более поздний {@code last_opened_at}. */
    public void mergeUserBookmarks(long userId, List<long[]> entries) throws SQLException {
        if (entries == null || entries.isEmpty()) {
            return;
        }
        String selectSql = "SELECT last_opened_at FROM user_bookmarks WHERE user_id = ? AND book_id = ?";
        String upsertSql = "INSERT INTO user_bookmarks (user_id, book_id, last_opened_at) VALUES (?,?,?) " +
                "ON CONFLICT(user_id, book_id) DO UPDATE SET last_opened_at = excluded.last_opened_at";
        try (Connection conn = database.connect()) {
            conn.setAutoCommit(false);
            try (PreparedStatement select = conn.prepareStatement(selectSql);
                 PreparedStatement upsert = conn.prepareStatement(upsertSql)) {
                for (long[] entry : entries) {
                    long bookId = entry[0];
                    long incomingLast = entry[1];
                    if (bookId <= 0 || !bookExists(bookId)) {
                        continue;
                    }
                    Long mergedLast = incomingLast > 0 ? incomingLast : null;
                    select.setLong(1, userId);
                    select.setLong(2, bookId);
                    try (ResultSet rs = select.executeQuery()) {
                        if (rs.next()) {
                            long existing = rs.getLong("last_opened_at");
                            if (!rs.wasNull() && existing > 0) {
                                if (mergedLast == null || existing > mergedLast) {
                                    mergedLast = existing;
                                }
                            }
                        }
                    }
                    upsert.setLong(1, userId);
                    upsert.setLong(2, bookId);
                    if (mergedLast != null && mergedLast > 0) {
                        upsert.setLong(3, mergedLast);
                    } else {
                        upsert.setNull(3, java.sql.Types.INTEGER);
                    }
                    upsert.addBatch();
                }
                upsert.executeBatch();
            }
            conn.commit();
        }
    }

    /** Создаёт или обновляет одну закладку (через {@link #mergeUserBookmarks}). */
    public void upsertUserBookmark(long userId, long bookId, Long lastOpenedAt) throws SQLException {
        if (bookId <= 0 || !bookExists(bookId)) {
            throw new SQLException("book not found");
        }
        List<long[]> one = new ArrayList<>(1);
        one.add(new long[]{bookId, lastOpenedAt != null && lastOpenedAt > 0 ? lastOpenedAt : 0L});
        mergeUserBookmarks(userId, one);
    }

    /** Удаляет закладки пользователя для указанных book id. */
    public int deleteUserBookmarksBatch(long userId, List<Long> bookIds) throws SQLException {
        if (bookIds == null || bookIds.isEmpty()) {
            return 0;
        }
        StringBuilder sb = new StringBuilder("DELETE FROM user_bookmarks WHERE user_id = ? AND book_id IN (");
        for (int i = 0; i < bookIds.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('?');
        }
        sb.append(')');
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(sb.toString())) {
            ps.setLong(1, userId);
            for (int i = 0; i < bookIds.size(); i++) {
                ps.setLong(i + 2, bookIds.get(i));
            }
            return ps.executeUpdate();
        }
    }

    /** Маппинг строки join {@code user_bookmarks} + {@code books}. */
    private static UserBookmarkRow mapUserBookmark(ResultSet rs) throws SQLException {
        byte[] iconData = rs.getBytes("icon_data");
        if (rs.wasNull()) {
            iconData = null;
        }
        Long lastOpened = rs.getLong("last_opened_at");
        if (rs.wasNull()) {
            lastOpened = null;
        }
        String name = rs.getString("name");
        if (rs.wasNull()) {
            name = null;
        }
        String iconMime = rs.getString("icon_mime");
        if (rs.wasNull()) {
            iconMime = null;
        }
        return new UserBookmarkRow(
                rs.getLong("book_id"),
                lastOpened,
                name,
                null,
                iconMime,
                iconData
        );
    }

    /** Удаляет пользователя и связанные данные (книги, оценки, коды подтверждения). */
    public void deleteUserCascade(long userId) throws SQLException {
        try (Connection conn = database.connect()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psCodes = conn.prepareStatement("DELETE FROM verification_codes WHERE lower(email) = lower((SELECT email FROM users WHERE id = ?))");
                 PreparedStatement psRatings = conn.prepareStatement("DELETE FROM book_ratings WHERE user_id = ?");
                 PreparedStatement psBooksRatings = conn.prepareStatement("DELETE FROM book_ratings WHERE book_id IN (SELECT id FROM books WHERE uploaded_by_user_id = ?)");
                 PreparedStatement psBooks = conn.prepareStatement("DELETE FROM books WHERE uploaded_by_user_id = ?");
                 PreparedStatement psUser = conn.prepareStatement("DELETE FROM users WHERE id = ?")) {
                psCodes.setLong(1, userId);
                psCodes.executeUpdate();
                psRatings.setLong(1, userId);
                psRatings.executeUpdate();
                psBooksRatings.setLong(1, userId);
                psBooksRatings.executeUpdate();
                psBooks.setLong(1, userId);
                psBooks.executeUpdate();
                psUser.setLong(1, userId);
                psUser.executeUpdate();
            }
            conn.commit();
        }
    }

    /** Удаляет все книги и связанные оценки. */
    public int deleteAllBooks() throws SQLException {
        try (Connection conn = database.connect()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psRatings = conn.prepareStatement("DELETE FROM book_ratings");
                 PreparedStatement psBooks = conn.prepareStatement("DELETE FROM books")) {
                psRatings.executeUpdate();
                int deletedBooks = psBooks.executeUpdate();
                conn.commit();
                return deletedBooks;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    /** Подставляет параметры в {@link PreparedStatement} по порядку. */
    private static void bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object p = params.get(i);
            int idx = i + 1;
            if (p == null) {
                ps.setObject(idx, null);
            } else if (p instanceof Long) {
                ps.setLong(idx, (Long) p);
            } else if (p instanceof Integer) {
                ps.setInt(idx, (Integer) p);
            } else if (p instanceof byte[]) {
                ps.setBytes(idx, (byte[]) p);
            } else {
                ps.setString(idx, String.valueOf(p));
            }
        }
    }
}
