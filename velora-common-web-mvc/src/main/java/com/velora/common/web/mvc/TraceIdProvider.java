package com.velora.common.web.mvc;

/** Supplies the current trace id without depending on a tracing library. */
public interface TraceIdProvider {

    /**
     * Returns the trace id of the current request.
     *
     * @return the trace id, or {@code null} when none exists; implementations never generate one
     */
    String getTraceId();
}
