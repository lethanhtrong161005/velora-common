package com.velora.common.core.exception;

import com.velora.common.core.util.StringUtils;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * Immutable description of one error, optionally tied to an input field.
 *
 * <p>Instances are thread-safe and compared by value.
 */
@Getter
@EqualsAndHashCode
@ToString
public final class ErrorDetail {

    private final String field;
    private final String message;

    /**
     * Creates an error detail.
     *
     * @param field   the input field the error relates to; {@code null} when it is not tied to a field
     * @param message the plain-text error message; must not be {@code null} or blank
     * @throws IllegalArgumentException if {@code message} is {@code null} or blank
     */
    public ErrorDetail(String field, String message) {
        if (StringUtils.isBlank(message)) {
            throw new IllegalArgumentException("message must not be null or blank");
        }
        this.field = field;
        this.message = message;
    }

    /**
     * Creates an error detail that is not tied to a field.
     *
     * @param message the plain-text error message; must not be {@code null} or blank
     * @throws IllegalArgumentException if {@code message} is {@code null} or blank
     */
    public ErrorDetail(String message) {
        this(null, message);
    }
}
