package com.eduvision.util;

import java.util.List;
import java.util.Objects;

/**
 * Immutable generic page envelope returned by read endpoints that paginate a collection.
 *
 * @param <T> element type
 */
public final class PaginatedResult<T> {

    private final List<T> items;
    private final int page;
    private final int size;
    private final long total;
    private final int totalPages;

    public PaginatedResult(List<T> items, int page, int size, long total) {
        if (page < 0) {
            throw new IllegalArgumentException("page must be >= 0");
        }
        if (size <= 0) {
            throw new IllegalArgumentException("size must be > 0");
        }
        if (total < 0) {
            throw new IllegalArgumentException("total must be >= 0");
        }
        this.items = List.copyOf(Objects.requireNonNull(items, "items"));
        this.page = page;
        this.size = size;
        this.total = total;
        this.totalPages = total == 0 ? 0 : (int) ((total + size - 1) / size);
    }

    public static <T> PaginatedResult<T> of(List<T> items, int page, int size, long total) {
        return new PaginatedResult<>(items, page, size, total);
    }

    public List<T> getItems() {
        return items;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public long getTotal() {
        return total;
    }

    public int getTotalPages() {
        return totalPages;
    }
}
