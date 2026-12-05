package com.velora.common.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * Cursor-based pagination metadata. Cursors are opaque strings that this library only carries.
 * Immutable. Null cursors are written as {@code null}.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@JsonPropertyOrder({"type", "limit", "nextCursor", "previousCursor", "hasNext"})
public final class CursorPagination extends Pagination {

    @JsonProperty("nextCursor")
    private final String nextCursor;

    @JsonProperty("previousCursor")
    private final String previousCursor;

    private CursorPagination(int limit, String nextCursor, String previousCursor, boolean hasNext) {
        super(PaginationType.CURSOR, limit, hasNext);
        this.nextCursor = nextCursor;
        this.previousCursor = previousCursor;
    }

    /**
     * Builds cursor pagination.
     *
     * @param limit          the page size; must be positive
     * @param nextCursor     the opaque cursor of the next page; may be {@code null}
     * @param previousCursor the opaque cursor of the previous page; may be {@code null}
     * @param hasNext        whether more items follow
     * @return the pagination metadata
     * @throws IllegalArgumentException if {@code limit} is not positive
     */
    public static CursorPagination of(int limit, String nextCursor, String previousCursor, boolean hasNext) {
        return new CursorPagination(limit, nextCursor, previousCursor, hasNext);
    }
}
