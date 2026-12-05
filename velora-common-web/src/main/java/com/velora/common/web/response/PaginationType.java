package com.velora.common.web.response;

/** Discriminator of the {@link Pagination} variants, serialized as the {@code type} property. */
public enum PaginationType {
    /** Page-based pagination. */
    OFFSET,
    /** Opaque cursor-based pagination. */
    CURSOR
}
