package com.velora.common.core.util;

import java.util.Objects;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Shared string constants and null-safe string predicates.
 *
 * <p>Provided in {@code velora-common-core} so modules and services do not need an external
 * third-party utility library for common string checks.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class StringUtils {

    /** The shared empty string constant {@code ""}. */
    public static final String EMPTY = "";

    /**
     * Returns whether the given string is {@code null} or empty ({@code ""}).
     *
     * @param value the string to check; may be {@code null}
     * @return {@code true} if {@code null} or length zero
     */
    public static boolean isEmpty(String value) {
        return Objects.isNull(value) || value.isEmpty();
    }

    /**
     * Returns whether the given string is {@code null}, empty or contains only whitespace.
     *
     * @param value the string to check; may be {@code null}
     * @return {@code true} if {@code null} or blank
     */
    public static boolean isBlank(String value) {
        return Objects.isNull(value) || value.isBlank();
    }

    /**
     * Returns whether the given string is non-null and contains at least one non-whitespace character.
     *
     * @param value the string to check; may be {@code null}
     * @return {@code true} if not blank
     */
    public static boolean isNotBlank(String value) {
        return !isBlank(value);
    }

    /**
     * Returns {@code value} if it is not blank, or {@code defaultValue} otherwise.
     *
     * @param value        the candidate string; may be {@code null}
     * @param defaultValue the fallback value when {@code value} is {@code null} or blank
     * @return {@code value} when non-blank, otherwise {@code defaultValue}
     */
    public static String defaultIfBlank(String value, String defaultValue) {
        return isBlank(value) ? defaultValue : value;
    }
}
