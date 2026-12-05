package com.velora.common.web.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;

/**
 * Success response carrying a plain message, the payload and optional pagination.
 *
 * <p>Instances are immutable. {@code pagination}, {@code path} and {@code traceId} are omitted
 * from JSON when {@code null}. The body never contains {@code errors}. {@code path},
 * {@code traceId} and {@code time} are supplied by the caller; this library neither reads request
 * context nor generates trace ids.
 *
 * @param <T> the payload type
 */
@Getter
@EqualsAndHashCode
@ToString
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"success", "message", "data", "pagination", "path", "traceId", "time"})
public final class ApiResponse<T> {

    @JsonProperty("success")
    private final boolean success = true;
    private final String message;
    private final T data;
    private final Pagination pagination;
    private final String path;
    private final String traceId;
    private final Instant time;

    /**
     * Builds a success response for a single object, with {@code time} set to now.
     *
     * @param message the plain-text message
     * @param data    the payload
     * @param path    the request path; may be {@code null}
     * @param traceId the trace id; may be {@code null}
     * @param <T>     the payload type
     * @return the response
     */
    public static <T> ApiResponse<T> ok(String message, T data, String path, String traceId) {
        return ok(message, data, path, traceId, Instant.now());
    }

    /**
     * Builds a success response for a single object.
     *
     * @param message the plain-text message
     * @param data    the payload
     * @param path    the request path; may be {@code null}
     * @param traceId the trace id; may be {@code null}
     * @param time    the response time
     * @param <T>     the payload type
     * @return the response
     */
    public static <T> ApiResponse<T> ok(String message, T data, String path, String traceId,
                                        Instant time) {
        return new ApiResponse<>(message, data, null, path, traceId, time);
    }

    /**
     * Builds a list response, with {@code time} set to now.
     *
     * @param message    the plain-text message
     * @param items      the items; {@code null} is treated as an empty list
     * @param pagination the pagination metadata
     * @param path       the request path; may be {@code null}
     * @param traceId    the trace id; may be {@code null}
     * @param <T>        the item type
     * @return the response whose data is always a list
     */
    public static <T> ApiResponse<List<T>> page(String message, List<T> items, Pagination pagination,
                                                String path, String traceId) {
        return page(message, items, pagination, path, traceId, Instant.now());
    }

    /**
     * Builds a list response.
     *
     * @param message    the plain-text message
     * @param items      the items; {@code null} is treated as an empty list
     * @param pagination the pagination metadata
     * @param path       the request path; may be {@code null}
     * @param traceId    the trace id; may be {@code null}
     * @param time       the response time
     * @param <T>        the item type
     * @return the response whose data is always a list
     */
    public static <T> ApiResponse<List<T>> page(String message, List<T> items, Pagination pagination,
                                                String path, String traceId, Instant time) {
        List<T> data = Objects.requireNonNullElseGet(items, ArrayList::new);
        return new ApiResponse<>(message, data, pagination, path, traceId, time);
    }
}
