package com.velora.common.web.response;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.velora.common.core.exception.ErrorDetail;
import com.velora.common.core.exception.HttpException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ApiResponseTest {

    private static final Instant T = Instant.parse("2026-09-19T13:05:00Z");
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private JsonNode json(Object o) throws Exception {
        return mapper.readTree(mapper.writeValueAsString(o));
    }

    @Test
    void successSingleObject() throws Exception {
        JsonNode n = json(ApiResponse.ok("done", Map.of("id", "1"), "/p", "t", T));
        assertThat(n.get("success").asBoolean()).isTrue();
        assertThat(n.get("message").isTextual()).isTrue();
        assertThat(n.has("errors")).isFalse();
        assertThat(n.has("pagination")).isFalse();
        assertThat(n.get("data").get("id").asText()).isEqualTo("1");
        assertThat(n.get("time").asText()).isEqualTo("2026-09-19T13:05:00Z");
    }

    @Test
    void emptyListAndPagination() throws Exception {
        JsonNode n = json(ApiResponse.page("ok", List.of(), OffsetPagination.of(1, 10, 0), "/p", "t", T));
        assertThat(n.get("data").isArray()).isTrue();
        assertThat(n.get("data")).isEmpty();
        assertThat(n.has("pagination")).isTrue();
        assertThat(json(ApiResponse.page("ok", null, OffsetPagination.of(1, 10, 0), "/p", "t")).get("data").isArray())
                .isTrue();
    }

    @Test
    void offsetPaginationComputation() {
        OffsetPagination first = OffsetPagination.of(1, 10, 45);
        assertThat(first.getTotalPages()).isEqualTo(5);
        assertThat(first.isHasNext()).isTrue();
        assertThat(first.isHasPrevious()).isFalse();
        OffsetPagination mid = OffsetPagination.of(3, 10, 45);
        assertThat(mid.isHasNext()).isTrue();
        assertThat(mid.isHasPrevious()).isTrue();
        OffsetPagination last = OffsetPagination.of(5, 10, 45);
        assertThat(last.isHasNext()).isFalse();
        assertThat(last.isHasPrevious()).isTrue();
        OffsetPagination zero = OffsetPagination.of(1, 10, 0);
        assertThat(zero.getTotalPages()).isZero();
        assertThat(zero.isHasNext()).isFalse();
        assertThat(zero.isHasPrevious()).isFalse();
    }

    @Test
    void cursorPaginationJson() throws Exception {
        JsonNode n = json(CursorPagination.of(10, "abc", null, true));
        assertThat(n.get("type").asText()).isEqualTo("CURSOR");
        assertThat(n.has("totalItems")).isFalse();
        assertThat(n.has("totalPages")).isFalse();
        assertThat(n.has("previousCursor")).isTrue();
        assertThat(n.get("previousCursor").isNull()).isTrue();
    }

    @Test
    void typeWrittenExactlyOnce() throws Exception {
        for (Pagination p : List.of(OffsetPagination.of(1, 10, 5), CursorPagination.of(10, null, null, false))) {
            String s = mapper.writeValueAsString(p);
            assertThat(s.split("\"type\"", -1)).hasSize(2);
        }
    }

    @Test
    void errorResponseFromHttpException() throws Exception {
        HttpException ex = new HttpException(400, List.of(
                new ErrorDetail("email", "Email is invalid."), new ErrorDetail("Other.")));
        ErrorResponse r = ErrorResponse.of(ex, "/p", "t", T);
        assertThat(r.isSuccess()).isFalse();
        assertThat(r.getErrors()).containsExactly(new ApiError("email", "Email is invalid."), new ApiError(null, "Other."));
        assertThatThrownBy(() -> r.getErrors().clear()).isInstanceOf(UnsupportedOperationException.class);

        JsonNode n = json(r);
        assertThat(n.get("success").asBoolean()).isFalse();
        assertThat(n.has("message")).isFalse();
        assertThat(n.get("errors")).hasSize(2);
        assertThat(n.get("errors").get(0).get("field").asText()).isEqualTo("email");
        assertThat(n.get("errors").get(1).has("field")).isFalse();
    }

    @Test
    void errorResponseRejectsBadErrors() {
        assertThatThrownBy(() -> new ErrorResponse(null, "/p", "t", T)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ErrorResponse(List.of(), "/p", "t", T)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void successFlags() {
        assertThat(ApiResponse.ok("m", "d", "/p", "t").isSuccess()).isTrue();
        assertThat(ErrorResponse.of(new HttpException(500, "x"), "/p", "t").isSuccess()).isFalse();
    }

    @Test
    void valueEqualityAndToString() {
        assertThat(OffsetPagination.of(1, 10, 45))
                .isEqualTo(OffsetPagination.of(1, 10, 45))
                .hasSameHashCodeAs(OffsetPagination.of(1, 10, 45))
                .isNotEqualTo(OffsetPagination.of(2, 10, 45));
        assertThat(CursorPagination.of(10, "a", null, true))
                .isEqualTo(CursorPagination.of(10, "a", null, true))
                .isNotEqualTo(CursorPagination.of(20, "a", null, true));
        assertThat(ApiResponse.ok("m", "d", "/p", "t", T))
                .isEqualTo(ApiResponse.ok("m", "d", "/p", "t", T));
        assertThat(ErrorResponse.of(new HttpException(400, "e"), "/p", "t", T))
                .isEqualTo(ErrorResponse.of(new HttpException(400, "e"), "/p", "t", T));
    }
}
