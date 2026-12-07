package com.velora.common.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.velora.common.core.exception.ErrorDetail;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import java.lang.reflect.Proxy;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ViolationMapperTest {

  @SuppressWarnings("unchecked")
  private static ConstraintViolation<Object> violation(String path, String message) {
    Path p =
        (Path)
            Proxy.newProxyInstance(
                Path.class.getClassLoader(),
                new Class<?>[] {Path.class},
                (proxy, m, a) -> Objects.equals(m.getName(), "toString") ? path : null);
    return (ConstraintViolation<Object>)
        Proxy.newProxyInstance(
            ConstraintViolation.class.getClassLoader(),
            new Class<?>[] {ConstraintViolation.class},
            (proxy, m, a) -> {
              switch (m.getName()) {
                case "getPropertyPath":
                  return p;
                case "getMessage":
                  return message;
                case "hashCode":
                  return System.identityHashCode(proxy);
                case "equals":
                  return proxy == a[0];
                case "toString":
                  return path + ":" + message;
                default:
                  return null;
              }
            });
  }

  @Test
  void sortsByFieldThenMessage() {
    Set<ConstraintViolation<Object>> set =
        new LinkedHashSet<>(
            List.of(violation("password", "B"), violation("email", "Z"), violation("email", "A")));
    assertThat(new DefaultViolationMapper().map(set))
        .containsExactly(
            new ErrorDetail("email", "A"),
            new ErrorDetail("email", "Z"),
            new ErrorDetail("password", "B"));
  }

  @Test
  void emptyWhenNoViolations() {
    assertThat(new DefaultViolationMapper().map(Set.of())).isEmpty();
  }

  @Test
  void customMapperIsUsed() {
    ViolationMapper custom = v -> List.of(new ErrorDetail("custom"));
    assertThat(custom.map(Set.of(violation("a", "b")))).containsExactly(new ErrorDetail("custom"));
  }
}
