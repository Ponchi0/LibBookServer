package com.samsung.api.server.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

public final class AppDatabase {
    private final String jdbcUrl;

    /** Открывает SQLite-файл, создаёт каталог и инициализирует схему. */
    public AppDatabase(Path dbFile) throws SQLException, IOException {
        if (dbFile.getParent() != null) {
            Files.createDirectories(dbFile.getParent());
        }
        jdbcUrl = "jdbc:sqlite:" + dbFile.toAbsolutePath();
        try (Connection conn = connect()) {
            initSchema(conn);
        }
    }

    /** Возвращает новое JDBC-соединение с базой. */
    public Connection connect() throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
    }

    /** Создаёт таблицы, индексы и выполняет миграции при необходимости. */
    private static void initSchema(Connection db) throws SQLException {
        try (Statement st = db.createStatement()) {
            st.execute(
                    "CREATE TABLE IF NOT EXISTS users (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                            "email TEXT NOT NULL UNIQUE COLLATE NOCASE," +
                            "password_hash TEXT NOT NULL," +
                            "name TEXT," +
                            "icon_mime TEXT," +
                            "icon_data BLOB" +
                            ")"
            );
            st.execute(
                    "CREATE TABLE IF NOT EXISTS books (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                            "name TEXT NOT NULL," +
                            "description TEXT," +
                            "text TEXT," +
                            "password_hash TEXT," +
                            "icon_mime TEXT," +
                            "icon_data BLOB," +
                            "tags TEXT NOT NULL DEFAULT '[]'," +
                            "all_ratings TEXT NOT NULL DEFAULT '[]'," +
                            "avg_rating REAL NOT NULL DEFAULT 0," +
                            "uploaded_by_user_id INTEGER NOT NULL," +
                            "FOREIGN KEY (uploaded_by_user_id) REFERENCES users(id)" +
                            ")"
            );
            st.execute("CREATE INDEX IF NOT EXISTS idx_books_uploader ON books(uploaded_by_user_id)");
            ensureBooksDescriptionColumn(db);
            ensureBooksTextColumn(db);
            ensureBooksRatingColumns(db);
            st.execute(
                    "CREATE TABLE IF NOT EXISTS book_ratings (" +
                            "book_id INTEGER NOT NULL," +
                            "user_id INTEGER NOT NULL," +
                            "rating INTEGER NOT NULL," +
                            "rated_at INTEGER NOT NULL," +
                            "PRIMARY KEY (book_id, user_id)," +
                            "FOREIGN KEY (book_id) REFERENCES books(id)," +
                            "FOREIGN KEY (user_id) REFERENCES users(id)" +
                            ")"
            );
            st.execute("CREATE INDEX IF NOT EXISTS idx_book_ratings_book ON book_ratings(book_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_book_ratings_rated_at ON book_ratings(rated_at)");
            st.execute(
                    "CREATE TABLE IF NOT EXISTS user_bookmarks (" +
                            "user_id INTEGER NOT NULL," +
                            "book_id INTEGER NOT NULL," +
                            "last_opened_at INTEGER," +
                            "PRIMARY KEY (user_id, book_id)," +
                            "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE," +
                            "FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE" +
                            ")"
            );
            st.execute("CREATE INDEX IF NOT EXISTS idx_user_bookmarks_user ON user_bookmarks(user_id)");
            st.execute(
                    "CREATE TABLE IF NOT EXISTS verification_codes (" +
                            "email TEXT NOT NULL COLLATE NOCASE," +
                            "purpose TEXT NOT NULL," +
                            "code TEXT NOT NULL," +
                            "expires_at INTEGER NOT NULL," +
                            "PRIMARY KEY (email, purpose)" +
                            ")"
            );
            migrateUsersTableIfLegacy(db);
            migrateBooksTableIfLegacy(db);
        }
    }

    /**
     * Старая Node-БД users (password, icon TEXT) — добавляем колонки Java-схемы.
     */
    private static void migrateUsersTableIfLegacy(Connection db) throws SQLException {
        Set<String> columns = readTableColumns(db, "users");
        if (columns.isEmpty()) {
            return;
        }
        try (Statement st = db.createStatement()) {
            if (!columns.contains("password_hash")) {
                st.execute("ALTER TABLE users ADD COLUMN password_hash TEXT");
                if (columns.contains("password")) {
                    st.execute("UPDATE users SET password_hash = password WHERE password_hash IS NULL");
                }
                System.out.println("Added users.password_hash column.");
            }
            columns = readTableColumns(db, "users");
            if (!columns.contains("icon_mime")) {
                st.execute("ALTER TABLE users ADD COLUMN icon_mime TEXT");
                System.out.println("Added users.icon_mime column.");
            }
            columns = readTableColumns(db, "users");
            if (!columns.contains("icon_data")) {
                st.execute("ALTER TABLE users ADD COLUMN icon_data BLOB");
                System.out.println("Added users.icon_data column.");
            }
            columns = readTableColumns(db, "users");
            if (!columns.contains("name")) {
                st.execute("ALTER TABLE users ADD COLUMN name TEXT");
                System.out.println("Added users.name column.");
            }
        }
    }

    /**
     * Старая Node-БД (description, icon TEXT) несовместима с Java-сервером — пересоздаём books.
     */
    private static void migrateBooksTableIfLegacy(Connection db) throws SQLException {
        Set<String> columns = new HashSet<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(books)")) {
            while (rs.next()) {
                columns.add(rs.getString("name").toLowerCase());
            }
        }
        if (columns.isEmpty()) {
            return;
        }
        if (columns.contains("password_hash") && columns.contains("uploaded_by_user_id")) {
            ensureBooksDescriptionColumn(db);
            ensureBooksTextColumn(db);
            ensureBooksRatingColumns(db);
            return;
        }
        try (Statement st = db.createStatement()) {
            st.execute("DROP TABLE IF EXISTS books");
            st.execute(
                    "CREATE TABLE books (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                            "name TEXT NOT NULL," +
                            "description TEXT," +
                            "text TEXT," +
                            "password_hash TEXT," +
                            "icon_mime TEXT," +
                            "icon_data BLOB," +
                            "tags TEXT NOT NULL DEFAULT '[]'," +
                            "uploaded_by_user_id INTEGER NOT NULL," +
                            "all_ratings TEXT NOT NULL DEFAULT '[]'," +
                            "avg_rating REAL NOT NULL DEFAULT 0," +
                            "FOREIGN KEY (uploaded_by_user_id) REFERENCES users(id)" +
                            ")"
            );
            st.execute("CREATE INDEX IF NOT EXISTS idx_books_uploader ON books(uploaded_by_user_id)");
        }
        System.out.println("Books table migrated from legacy Node schema (old book rows were removed).");
    }

    /** Добавляет колонку {@code description}, если её нет в старой схеме. */
    private static void ensureBooksDescriptionColumn(Connection db) throws SQLException {
        Set<String> columns = new HashSet<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(books)")) {
            while (rs.next()) {
                columns.add(rs.getString("name").toLowerCase());
            }
        }
        if (columns.isEmpty() || columns.contains("description")) {
            return;
        }
        try (Statement st = db.createStatement()) {
            st.execute("ALTER TABLE books ADD COLUMN description TEXT");
        }
        System.out.println("Added books.description column.");
    }

    /** Добавляет колонку {@code text}, если её нет в старой схеме. */
    private static void ensureBooksTextColumn(Connection db) throws SQLException {
        Set<String> columns = new HashSet<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(books)")) {
            while (rs.next()) {
                columns.add(rs.getString("name").toLowerCase());
            }
        }
        if (columns.isEmpty() || columns.contains("text")) {
            return;
        }
        try (Statement st = db.createStatement()) {
            st.execute("ALTER TABLE books ADD COLUMN text TEXT");
        }
        System.out.println("Added books.text column.");
    }

    /** Добавляет {@code all_ratings} и {@code avg_rating}, заполняя из {@code book_ratings}. */
    private static void ensureBooksRatingColumns(Connection db) throws SQLException {
        Set<String> columns = readBookColumns(db);
        if (columns.isEmpty()) {
            return;
        }
        try (Statement st = db.createStatement()) {
            if (!columns.contains("all_ratings")) {
                st.execute("ALTER TABLE books ADD COLUMN all_ratings TEXT NOT NULL DEFAULT '[]'");
                if (columns.contains("ratings")) {
                    st.execute("UPDATE books SET all_ratings = ratings");
                } else {
                    st.execute(
                            "UPDATE books SET all_ratings = COALESCE(" +
                                    "(SELECT '[' || GROUP_CONCAT(rating) || ']' FROM book_ratings WHERE book_id = books.id), '[]')"
                    );
                }
                System.out.println("Added books.all_ratings (Все оценки).");
            }
            columns = readBookColumns(db);
            if (!columns.contains("avg_rating")) {
                st.execute("ALTER TABLE books ADD COLUMN avg_rating REAL NOT NULL DEFAULT 0");
                st.execute(
                        "UPDATE books SET avg_rating = COALESCE(" +
                                "(SELECT AVG(CAST(rating AS REAL)) FROM book_ratings WHERE book_id = books.id), 0)"
                );
                System.out.println("Added books.avg_rating (средний рейтинг).");
            }
        }
    }

    /** Имена колонок таблицы {@code books} (нижний регистр). */
    private static Set<String> readBookColumns(Connection db) throws SQLException {
        return readTableColumns(db, "books");
    }

    /** Имена колонок указанной таблицы (нижний регистр). */
    private static Set<String> readTableColumns(Connection db, String table) throws SQLException {
        Set<String> columns = new HashSet<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                columns.add(rs.getString("name").toLowerCase());
            }
        }
        return columns;
    }
}
