package com.velora.common.core.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StringUtilsTest {

    @Test
    void emptyAndBlankPredicates() {
        assertThat(StringUtils.EMPTY).isEmpty();
        assertThat(StringUtils.isEmpty(null)).isTrue();
        assertThat(StringUtils.isEmpty(StringUtils.EMPTY)).isTrue();
        assertThat(StringUtils.isEmpty(" ")).isFalse();

        assertThat(StringUtils.isBlank(null)).isTrue();
        assertThat(StringUtils.isBlank(StringUtils.EMPTY)).isTrue();
        assertThat(StringUtils.isBlank("   ")).isTrue();
        assertThat(StringUtils.isBlank("a")).isFalse();

        assertThat(StringUtils.isNotBlank("a")).isTrue();
        assertThat(StringUtils.isNotBlank("  ")).isFalse();

        assertThat(StringUtils.defaultIfBlank(null, "fallback")).isEqualTo("fallback");
        assertThat(StringUtils.defaultIfBlank("  ", "fallback")).isEqualTo("fallback");
        assertThat(StringUtils.defaultIfBlank("ok", "fallback")).isEqualTo("ok");
    }
}
