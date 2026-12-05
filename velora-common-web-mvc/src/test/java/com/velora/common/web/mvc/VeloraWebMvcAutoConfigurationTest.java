package com.velora.common.web.mvc;

import static org.assertj.core.api.Assertions.assertThat;

import com.velora.common.validation.DefaultViolationMapper;
import com.velora.common.validation.ViolationMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class VeloraWebMvcAutoConfigurationTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(VeloraWebMvcAutoConfiguration.class));

    @Test
    void registersDefaults() {
        runner.run(ctx -> {
            assertThat(ctx).hasSingleBean(GlobalExceptionHandler.class);
            assertThat(ctx).doesNotHaveBean(ResponseFactory.class);
            assertThat(ctx.getBean(TraceIdProvider.class)).isInstanceOf(MdcTraceIdProvider.class);
            assertThat(ctx.getBean(ViolationMapper.class)).isInstanceOf(DefaultViolationMapper.class);
        });
    }

    @Test
    void switchedOffByProperty() {
        runner.withPropertyValues("velora.web.exception-handler.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(GlobalExceptionHandler.class));
    }

    @Configuration
    static class Custom {
        @Bean
        TraceIdProvider traceIdProvider() {
            return () -> "fixed";
        }
    }

    @Test
    void backsOffForUserBean() {
        runner.withUserConfiguration(Custom.class).run(ctx -> {
            assertThat(ctx).hasSingleBean(TraceIdProvider.class);
            assertThat(ctx.getBean(TraceIdProvider.class).getTraceId()).isEqualTo("fixed");
        });
    }
}
