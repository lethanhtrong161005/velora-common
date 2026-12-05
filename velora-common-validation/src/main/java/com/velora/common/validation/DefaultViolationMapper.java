package com.velora.common.validation;

import com.velora.common.core.exception.ErrorDetail;
import com.velora.common.core.util.StringUtils;
import jakarta.validation.ConstraintViolation;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Default {@link ViolationMapper}. Uses the violation property path as {@code field} and sorts the
 * result by field ascending, then message ascending, so the first error is stable between calls.
 * A {@code null} or empty property path becomes a {@code null} field. Stateless and thread-safe.
 */
public final class DefaultViolationMapper implements ViolationMapper {

    private static final Comparator<ErrorDetail> ORDER = Comparator
            .comparing(ErrorDetail::getField, Comparator.nullsFirst(Comparator.<String>naturalOrder()))
            .thenComparing(ErrorDetail::getMessage);

    @Override
    public List<ErrorDetail> map(Set<? extends ConstraintViolation<?>> violations) {
        if (Objects.isNull(violations) || violations.isEmpty()) {
            return List.of();
        }
        return violations.stream()
                .map(v -> {
                    String path = Objects.toString(v.getPropertyPath(), StringUtils.EMPTY);
                    String message = StringUtils.defaultIfBlank(v.getMessage(), "Invalid value.");
                    return new ErrorDetail(StringUtils.isEmpty(path) ? null : path, message);
                })
                .sorted(ORDER)
                .collect(Collectors.toList());
    }
}
