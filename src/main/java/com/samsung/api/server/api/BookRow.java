package com.samsung.api.server.api;

import java.util.Collections;
import java.util.List;

public final class BookRow {
    public final long id;
    public final String name;
    public final String description;
    public final String text;
    /** Все оценки (колонка all_ratings, JSON-массив int). */
    public final List<Integer> allRatings;
    /** Средний рейтинг (колонка avg_rating). */
    public final float avgRating;
    public final int ratingsCount;
    public final String iconMime;
    public final byte[] iconData;
    public final String tags;
    public final long uploadedByUserId;
    public final String uploaderEmail;

    /** Строка книги из БД с рейтингами и данными загрузчика. */
    public BookRow(long id, String name, String description, String text, List<Integer> allRatings,
                   float avgRating, int ratingsCount,
                   String iconMime, byte[] iconData,
                   String tags, long uploadedByUserId, String uploaderEmail) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.text = text;
        this.allRatings = allRatings != null ? allRatings : Collections.emptyList();
        this.avgRating = avgRating;
        this.ratingsCount = ratingsCount;
        this.iconMime = iconMime;
        this.iconData = iconData;
        this.tags = tags;
        this.uploadedByUserId = uploadedByUserId;
        this.uploaderEmail = uploaderEmail;
    }
}
