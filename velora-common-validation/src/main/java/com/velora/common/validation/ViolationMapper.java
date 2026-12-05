package com.velora.common.validation;

import com.velora.common.core.exception.ErrorDetail;
import jakarta.validation.ConstraintViolation;
import java.util.List;
import java.util.Set;

/** Strategy that converts Jakarta Validation violations into {@link ErrorDetail} items. */
public interface ViolationMapper {

    /**
     * Converts violations into error details. Does not throw an exception for the violations; the
     * caller decides how to report the result (typically {@code new HttpException(400, errors)}).
     *
     * @param violations the violations; may be empty
     * @return the error details, empty when there are no violations
     */
    List<ErrorDetail> map(Set<? extends ConstraintViolation<?>> violations);
}
