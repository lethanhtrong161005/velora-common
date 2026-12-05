package com.velora.common.web.mvc;

import com.velora.common.core.util.StringUtils;
import org.slf4j.MDC;

/** Default {@link TraceIdProvider} that reads the MDC key {@code traceId} (used by Micrometer Tracing). */
public final class MdcTraceIdProvider implements TraceIdProvider {

    /** The MDC key holding the trace id. */
    public static final String MDC_KEY = "traceId";

    @Override
    public String getTraceId() {
        String id = MDC.get(MDC_KEY);
        return StringUtils.isBlank(id) ? null : id;
    }
}
