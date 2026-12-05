package com.velora.common.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.Objects;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * Base of pagination metadata. A new variant is a new subclass plus one {@code @JsonSubTypes} entry.
 *
 * <p>Subclasses must keep {@code limit} positive and return their own constant for {@code type}.
 * Instances are immutable.
 */
@Getter
@EqualsAndHashCode
@ToString
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXISTING_PROPERTY,
        property = "type", visible = true)
@JsonSubTypes({
        @JsonSubTypes.Type(value = OffsetPagination.class, name = "OFFSET"),
        @JsonSubTypes.Type(value = CursorPagination.class, name = "CURSOR")
})
public abstract class Pagination {

    @JsonProperty("type")
    private final PaginationType type;

    @JsonProperty("limit")
    private final int limit;

    @JsonProperty("hasNext")
    private final boolean hasNext;

    /**
     * Creates the common part of pagination metadata.
     *
     * @param type    the variant discriminator; must not be {@code null}
     * @param limit   the page size; must be positive
     * @param hasNext whether more items follow
     * @throws IllegalArgumentException if {@code type} is null or {@code limit} is not positive
     */
    protected Pagination(PaginationType type, int limit, boolean hasNext) {
        if (Objects.isNull(type)) {
            throw new IllegalArgumentException("type must not be null");
        }
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive: " + limit);
        }
        this.type = type;
        this.limit = limit;
        this.hasNext = hasNext;
    }
}
