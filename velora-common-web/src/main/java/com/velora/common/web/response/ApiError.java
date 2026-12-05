package com.velora.common.web.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.velora.common.core.exception.ErrorDetail;
import java.util.Objects;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * One error item of an {@link ErrorResponse}.
 *
 * <p>Immutable. {@code field} is omitted from JSON when {@code null}.
 */
@Getter
@EqualsAndHashCode
@ToString
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"field", "message"})
public final class ApiError {

    private final String field;
    private final String message;

    /**
     * Creates an error item.
     *
     * @param field   the input field; {@code null} (omitted from JSON) when not tied to a field
     * @param message the plain-text message; must not be {@code null}
     * @throws IllegalArgumentException if {@code message} is {@code null}
     */
    public ApiError(String field, String message) {
        if (Objects.isNull(message)) {
            throw new IllegalArgumentException("message must not be null");
        }
        this.field = field;
        this.message = message;
    }

    /**
     * Converts an {@link ErrorDetail}.
     *
     * @param detail the detail to convert; must not be {@code null}
     * @return the equivalent error item
     */
    public static ApiError from(ErrorDetail detail) {
        Objects.requireNonNull(detail, "detail");
        return new ApiError(detail.getField(), detail.getMessage());
    }
}
