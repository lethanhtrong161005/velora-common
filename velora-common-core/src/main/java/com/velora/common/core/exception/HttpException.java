package com.velora.common.core.exception;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import lombok.Getter;

/**
 * Business exception carrying an HTTP status code and at least one {@link ErrorDetail}.
 *
 * <p>Instances are immutable and thread-safe after construction. The status code is kept as a
 * plain {@code int} so that this module stays free of HTTP libraries. Messages are plain text
 * chosen by the service; the library never translates them.
 */
@Getter
public class HttpException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int statusCode;
    private final List<ErrorDetail> errors;

    /**
     * Creates an exception with one error that is not tied to a field.
     *
     * @param statusCode the HTTP status, between 400 and 599
     * @param message    the plain-text message; must not be {@code null} or blank
     * @throws IllegalArgumentException if the status is out of range or the message is blank
     */
    public HttpException(int statusCode, String message) {
        this(statusCode, List.of(new ErrorDetail(message)));
    }

    /**
     * Creates an exception with one error tied to a field.
     *
     * @param statusCode the HTTP status, between 400 and 599
     * @param field      the input field the error relates to; may be {@code null}
     * @param message    the plain-text message; must not be {@code null} or blank
     * @throws IllegalArgumentException if the status is out of range or the message is blank
     */
    public HttpException(int statusCode, String field, String message) {
        this(statusCode, List.of(new ErrorDetail(field, message)));
    }

    /**
     * Creates an exception with several errors.
     *
     * @param statusCode the HTTP status, between 400 and 599
     * @param errors     the errors, in the order they should be reported; must be non-empty and
     *                   contain no {@code null} element. The list is copied into an unmodifiable list.
     * @throws IllegalArgumentException if the status is out of range, or the list is null, empty
     *                                  or contains a null element
     */
    public HttpException(int statusCode, List<ErrorDetail> errors) {
        super(firstMessage(statusCode, errors));
        this.statusCode = statusCode;
        this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
    }

    private static String firstMessage(int statusCode, List<ErrorDetail> errors) {
        if (statusCode < 400 || statusCode > 599) {
            throw new IllegalArgumentException("statusCode must be between 400 and 599: " + statusCode);
        }
        if (Objects.isNull(errors) || errors.isEmpty()) {
            throw new IllegalArgumentException("errors must not be null or empty");
        }
        for (ErrorDetail e : errors) {
            if (Objects.isNull(e)) {
                throw new IllegalArgumentException("errors must not contain null elements");
            }
        }
        return errors.get(0).getMessage();
    }
}
