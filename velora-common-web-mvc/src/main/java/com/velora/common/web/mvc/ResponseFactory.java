package com.velora.common.web.mvc;

import com.velora.common.web.response.ApiResponse;
import com.velora.common.web.response.CursorPagination;
import com.velora.common.web.response.OffsetPagination;
import com.velora.common.web.response.Pagination;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Builds success {@link ResponseEntity} instances and fills {@code path} and {@code traceId}
 * automatically.
 *
 * <p>Must be called on a thread bound to a servlet request; outside a request {@code path} is
 * {@code null} and omitted from JSON. Trace ids are read from MDC. Stateless and thread-safe.
 */
public final class ResponseFactory {

    private static final TraceIdProvider TRACE_ID_PROVIDER = new MdcTraceIdProvider();

    private ResponseFactory() {
    }

    /**
     * Builds a 200 OK response without a payload ({@code data} is omitted from JSON).
     *
     * @param message the plain-text message
     * @return a 200 {@link ResponseEntity}
     */
    public static ResponseEntity<ApiResponse<Void>> ok(String message) {
        return ok(message, null);
    }

    /**
     * Builds a 200 OK response for a single object.
     *
     * @param message the plain-text message
     * @param data    the payload; omitted from JSON when {@code null}
     * @param <T>     the payload type
     * @return a 200 {@link ResponseEntity} whose body has the current request path and trace id
     */
    public static <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(buildBody(message, data));
    }

    /**
     * Builds a 201 Created response without a payload.
     *
     * @param message the plain-text message
     * @return a 201 {@link ResponseEntity}
     */
    public static ResponseEntity<ApiResponse<Void>> created(String message) {
        return created(message, null);
    }

    /**
     * Builds a 201 Created response for a newly created resource.
     *
     * @param message the plain-text message
     * @param data    the created resource payload; omitted from JSON when {@code null}
     * @param <T>     the payload type
     * @return a 201 {@link ResponseEntity}
     */
    public static <T> ResponseEntity<ApiResponse<T>> created(String message, T data) {
        return ResponseEntity.status(HttpStatus.CREATED).body(buildBody(message, data));
    }

    /**
     * Builds a 201 Created response with a {@code Location} header and no payload.
     *
     * @param location the URI of the created resource; must not be {@code null}
     * @param message  the plain-text message
     * @return a 201 {@link ResponseEntity} with the {@code Location} header set
     */
    public static ResponseEntity<ApiResponse<Void>> created(URI location, String message) {
        return created(location, message, null);
    }

    /**
     * Builds a 201 Created response with a {@code Location} header and payload.
     *
     * @param location the URI of the created resource; must not be {@code null}
     * @param message  the plain-text message
     * @param data     the created resource payload; omitted from JSON when {@code null}
     * @param <T>      the payload type
     * @return a 201 {@link ResponseEntity} with the {@code Location} header set
     */
    public static <T> ResponseEntity<ApiResponse<T>> created(URI location, String message, T data) {
        Objects.requireNonNull(location, "location must not be null");
        return ResponseEntity.created(location).body(buildBody(message, data));
    }

    /**
     * Builds a 202 Accepted response without a payload (for asynchronous processing).
     *
     * @param message the plain-text message
     * @return a 202 {@link ResponseEntity}
     */
    public static ResponseEntity<ApiResponse<Void>> accepted(String message) {
        return accepted(message, null);
    }

    /**
     * Builds a 202 Accepted response with a payload (for example a job or task summary).
     *
     * @param message the plain-text message
     * @param data    the payload; omitted from JSON when {@code null}
     * @param <T>     the payload type
     * @return a 202 {@link ResponseEntity}
     */
    public static <T> ResponseEntity<ApiResponse<T>> accepted(String message, T data) {
        return ResponseEntity.accepted().body(buildBody(message, data));
    }

    /**
     * Builds an empty 204 No Content response.
     *
     * @return a 204 {@link ResponseEntity} with no body
     */
    public static ResponseEntity<Void> noContent() {
        return ResponseEntity.noContent().build();
    }

    /**
     * Builds a non-error response with a custom HTTP status and no payload.
     *
     * @param status  a non-error HTTP status (1xx, 2xx or 3xx); must not be {@code null} or 4xx/5xx
     * @param message the plain-text message
     * @return a {@link ResponseEntity} with the given status
     * @throws IllegalArgumentException if {@code status} is {@code null} or an error status
     */
    public static ResponseEntity<ApiResponse<Void>> status(HttpStatusCode status, String message) {
        return status(status, message, null);
    }

    /**
     * Builds a non-error response with a custom HTTP status and payload.
     *
     * @param status  a non-error HTTP status (1xx, 2xx or 3xx); must not be {@code null} or 4xx/5xx
     * @param message the plain-text message
     * @param data    the payload; omitted from JSON when {@code null}
     * @param <T>     the payload type
     * @return a {@link ResponseEntity} with the given status
     * @throws IllegalArgumentException if {@code status} is {@code null} or an error status
     */
    public static <T> ResponseEntity<ApiResponse<T>> status(HttpStatusCode status, String message, T data) {
        if (Objects.isNull(status) || status.isError()) {
            throw new IllegalArgumentException("status must be a non-null non-error HTTP status: " + status);
        }
        return ResponseEntity.status(status).body(buildBody(message, data));
    }

    /**
     * Builds a 200 OK paginated list response.
     *
     * @param message    the plain-text message
     * @param items      the items; {@code null} is treated as empty
     * @param pagination the pagination metadata
     * @param <T>        the item type
     * @return a 200 {@link ResponseEntity} whose body has the current request path and trace id
     */
    public static <T> ResponseEntity<ApiResponse<List<T>>> page(
            String message, List<T> items, Pagination pagination) {
        return ResponseEntity.ok(
                ApiResponse.page(message, items, pagination, currentPath(), TRACE_ID_PROVIDER.getTraceId()));
    }

    /**
     * Builds a 200 OK offset-paginated list response.
     *
     * @param message    the plain-text message
     * @param items      the items; {@code null} is treated as empty
     * @param page       the 1-based page number; must be at least 1
     * @param limit      the page size; must be positive
     * @param totalItems the total number of items; must not be negative
     * @param <T>        the item type
     * @return a 200 {@link ResponseEntity} with {@link OffsetPagination} metadata
     */
    public static <T> ResponseEntity<ApiResponse<List<T>>> page(
            String message, List<T> items, int page, int limit, long totalItems) {
        return page(message, items, OffsetPagination.of(page, limit, totalItems));
    }

    /**
     * Builds a 200 OK cursor-paginated list response.
     *
     * @param message        the plain-text message
     * @param items          the items; {@code null} is treated as empty
     * @param limit          the page size; must be positive
     * @param nextCursor     the opaque next cursor; may be {@code null}
     * @param previousCursor the opaque previous cursor; may be {@code null}
     * @param hasNext        whether more items follow
     * @param <T>            the item type
     * @return a 200 {@link ResponseEntity} with {@link CursorPagination} metadata
     */
    public static <T> ResponseEntity<ApiResponse<List<T>>> page(
            String message, List<T> items, int limit, String nextCursor,
            String previousCursor, boolean hasNext) {
        return page(message, items, CursorPagination.of(limit, nextCursor, previousCursor, hasNext));
    }

    private static <T> ApiResponse<T> buildBody(String message, T data) {
        return ApiResponse.ok(message, data, currentPath(), TRACE_ID_PROVIDER.getTraceId());
    }

    static String currentPath() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes) {
            HttpServletRequest request =
                    ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getRequest();
            return request.getRequestURI();
        }
        return null;
    }
}
