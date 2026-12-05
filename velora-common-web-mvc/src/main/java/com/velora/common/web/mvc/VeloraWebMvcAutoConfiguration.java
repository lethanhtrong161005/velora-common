package com.velora.common.web.mvc;

import com.velora.common.validation.DefaultViolationMapper;
import com.velora.common.validation.ViolationMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

/**
 * Registers the VELORA Spring MVC beans for servlet web applications. Every bean backs off when the
 * service defines its own. {@code velora.web.exception-handler.enabled=false} switches the exception
 * handler off.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class VeloraWebMvcAutoConfiguration {

    /**
     * Registers the default MDC-based trace id provider.
     *
     * @return the provider
     */
    @Bean
    @ConditionalOnMissingBean
    public TraceIdProvider traceIdProvider() {
        return new MdcTraceIdProvider();
    }

    /**
     * Registers the default violation mapper.
     *
     * @return the mapper
     */
    @Bean
    @ConditionalOnMissingBean
    public ViolationMapper violationMapper() {
        return new DefaultViolationMapper();
    }

    /**
     * Registers the response factory.
     *
     * @param traceIdProvider the trace id provider
     * @return the factory
     */
    @Bean
    @ConditionalOnMissingBean
    public ResponseFactory responseFactory(TraceIdProvider traceIdProvider) {
        return new ResponseFactory(traceIdProvider);
    }

    /**
     * Registers the global exception handler.
     *
     * @param traceIdProvider the trace id provider
     * @param violationMapper the violation mapper
     * @return the handler
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "velora.web.exception-handler", name = "enabled",
            havingValue = "true", matchIfMissing = true)
    public GlobalExceptionHandler globalExceptionHandler(TraceIdProvider traceIdProvider,
                                                         ViolationMapper violationMapper) {
        return new GlobalExceptionHandler(traceIdProvider, violationMapper);
    }
}
