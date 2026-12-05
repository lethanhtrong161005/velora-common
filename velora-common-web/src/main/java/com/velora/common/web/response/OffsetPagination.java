package com.velora.common.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/** Page-based pagination metadata; {@code page} is 1-based. Immutable. */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@JsonPropertyOrder({"type", "page", "limit", "totalItems", "totalPages", "hasNext", "hasPrevious"})
public final class OffsetPagination extends Pagination {

    @JsonProperty("page")
    private final int page;

    @JsonProperty("totalItems")
    private final long totalItems;

    @JsonProperty("totalPages")
    private final int totalPages;

    @JsonProperty("hasPrevious")
    private final boolean hasPrevious;

    private OffsetPagination(int page, int limit, long totalItems, int totalPages, boolean hasNext,
                             boolean hasPrevious) {
        super(PaginationType.OFFSET, limit, hasNext);
        this.page = page;
        this.totalItems = totalItems;
        this.totalPages = totalPages;
        this.hasPrevious = hasPrevious;
    }

    /**
     * Builds offset pagination and derives {@code totalPages}, {@code hasNext} and {@code hasPrevious}.
     *
     * @param page       the 1-based page number; must be at least 1
     * @param limit      the page size; must be positive
     * @param totalItems the total number of items; must not be negative
     * @return the pagination metadata
     * @throws IllegalArgumentException if an argument is out of range
     */
    public static OffsetPagination of(int page, int limit, long totalItems) {
        if (page < 1) {
            throw new IllegalArgumentException("page must be at least 1: " + page);
        }
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive: " + limit);
        }
        if (totalItems < 0) {
            throw new IllegalArgumentException("totalItems must not be negative: " + totalItems);
        }
        int totalPages = totalItems == 0 ? 0 : (int) ((totalItems - 1) / limit + 1);
        return new OffsetPagination(page, limit, totalItems, totalPages, page < totalPages, page > 1);
    }
}
