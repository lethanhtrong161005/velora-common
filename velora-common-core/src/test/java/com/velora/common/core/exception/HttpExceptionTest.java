package com.velora.common.core.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class HttpExceptionTest {

    @Test
    void messageOnly() {
        HttpException ex = new HttpException(401, "Invalid username or password.");
        assertThat(ex.getStatusCode()).isEqualTo(401);
        assertThat(ex.getErrors()).hasSize(1);
        assertThat(ex.getErrors().get(0).getField()).isNull();
        assertThat(ex.getMessage()).isEqualTo("Invalid username or password.");
    }

    @Test
    void fieldAndMessage() {
        HttpException ex = new HttpException(409, "email", "Email already exists.");
        assertThat(ex.getErrors()).containsExactly(new ErrorDetail("email", "Email already exists."));
    }

    @Test
    void listKeepsOrderAndIsUnmodifiable() {
        List<ErrorDetail> src = new ArrayList<>(List.of(new ErrorDetail("email", "A"), new ErrorDetail("password", "B")));
        HttpException ex = new HttpException(400, src);
        src.clear();
        assertThat(ex.getErrors()).extracting(ErrorDetail::getMessage).containsExactly("A", "B");
        assertThat(ex.getMessage()).isEqualTo("A");
        assertThatThrownBy(() -> ex.getErrors().add(new ErrorDetail("x")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> new HttpException(399, "m")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpException(600, "m")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpException(400, (String) null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpException(400, "  ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpException(400, (List<ErrorDetail>) null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpException(400, List.<ErrorDetail>of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpException(400, Arrays.asList(new ErrorDetail("a"), null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void errorDetailEquality() {
        ErrorDetail a = new ErrorDetail("f", "m");
        ErrorDetail b = new ErrorDetail("f", "m");
        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
        assertThat(a).isNotEqualTo(new ErrorDetail(null, "m"));
    }
}
