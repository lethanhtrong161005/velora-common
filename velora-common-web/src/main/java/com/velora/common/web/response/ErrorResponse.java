package com.velora.common.web.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.velora.common.core.exception.HttpException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * Error response carrying at least one {@link ApiError}. The body never contains {@code message}.
 *
 * <p>Instances are immutable. {@code path} and {@code traceId} are omitted from JSON when
 * {@code null}. Create instances only through {@link #of(HttpException, String, String)} or
 * {@link #of(HttpException, String, String, Instant)}.
 */
@Getter
@EqualsAndHashCode
@ToString
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"success", "errors", "path", "traceId", "time"})
public final class ErrorResponse {

    @JsonProperty("success")
    private final boolean success = false;
    private final List<ApiError> errors;
    private final String path;
    private final String traceId;
    private final Instant time;

    /**
     * Creates an error response.
     *
     * @param errors  the errors in reporting order; must be non-empty and free of nulls
     * @param path    the request path; may be {@code null} (omitted from JSON)
     * @param traceId the trace id; may be {@code null} (omitted from JSON)
     * @param time    the response time (serialized as ISO-8601 UTC by the consumer's mapper)
     * @throws IllegalArgumentException if {@code errors} is null, empty or contains a null element
     */
    ErrorResponse(List<ApiError> errors, String path, String traceId, Instant time) {
        if (Objects.isNull(errors) || errors.isEmpty()) {
            throw new IllegalArgumentException("errors must not be null or empty");
        }
        for (ApiError e : errors) {
            if (Objects.isNull(e)) {
                throw new IllegalArgumentException("errors must not contain null elements");
            }
        }
        this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
        this.path = path;
        this.traceId = traceId;
        this.time = time;
    }

    /**
     * Builds an error response from an {@link HttpException}, with {@code time} set to now.
     *
     * @param ex      the exception; its errors are mapped in order
     * @param path    the request path; may be {@code null}
     * @param traceId the trace id; may be {@code null}
     * @return the error response
     */
    public static ErrorResponse of(HttpException ex, String path, String traceId) {
        return of(ex, path, traceId, Instant.now());
    }

    /**
     * Builds an error response from an {@link HttpException}.
     *
     * @param ex      the exception; its errors are mapped in order
     * @param path    the request path; may be {@code null}
     * @param traceId the trace id; may be {@code null}
     * @param time    the response time
     * @return the error response
     */
    public static ErrorResponse of(HttpException ex, String path, String traceId, Instant time) {
        Objects.requireNonNull(ex, "ex must not be null");
        List<ApiError> errors = ex.getErrors().stream().map(ApiError::from).collect(Collectors.toList());
        return new ErrorResponse(errors, path, traceId, time);
    }
}
