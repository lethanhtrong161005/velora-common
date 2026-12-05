package com.velora.common.web.mvc;

import com.velora.common.core.exception.ErrorDetail;
import com.velora.common.core.exception.HttpException;
import com.velora.common.core.util.StringUtils;
import com.velora.common.validation.ViolationMapper;
import com.velora.common.web.response.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Single place that turns every exception into an {@link ErrorResponse}.
 *
 * <p>Each handler converts its exception into an {@link HttpException} and passes it to one shared
 * method, which responds with {@code ex.getStatusCode()} and {@code ErrorResponse.of(...)}.
 * Has the lowest precedence so a service's own advice wins. Stateless and thread-safe.
 */
@Slf4j
@RequiredArgsConstructor
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalExceptionHandler {

    private static final Comparator<ErrorDetail> ORDER = Comparator
            .comparing(ErrorDetail::getField, Comparator.nullsFirst(Comparator.<String>naturalOrder()))
            .thenComparing(ErrorDetail::getMessage);

    private final TraceIdProvider traceIdProvider;
    private final ViolationMapper violationMapper;

    /**
     * Handles business failures.
     *
     * @param ex      the exception
     * @param request the current request
     * @return the error response with the exception's status
     */
    @ExceptionHandler(HttpException.class)
    public ResponseEntity<ErrorResponse> handleHttp(HttpException ex, HttpServletRequest request) {
        return respond(ex, request);
    }

    /**
     * Handles bean validation failures of request bodies and bound parameters.
     *
     * @param ex      the exception
     * @param request the current request
     * @return a 400 response with one item per error, sorted by field then message
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<ErrorResponse> handleBind(BindException ex, HttpServletRequest request) {
        List<ErrorDetail> errors = new ArrayList<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            errors.add(new ErrorDetail(fe.getField(),
                    StringUtils.defaultIfBlank(fe.getDefaultMessage(), "Invalid value.")));
        }
        for (ObjectError oe : ex.getBindingResult().getGlobalErrors()) {
            errors.add(new ErrorDetail(null,
                    StringUtils.defaultIfBlank(oe.getDefaultMessage(), "Invalid value.")));
        }
        if (errors.isEmpty()) {
            errors.add(new ErrorDetail("Invalid request."));
        }
        errors.sort(ORDER);
        return respond(new HttpException(400, errors), request);
    }

    /**
     * Handles method-level constraint violations.
     *
     * @param ex      the exception
     * @param request the current request
     * @return a 400 response built from the {@link ViolationMapper}
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraint(ConstraintViolationException ex,
                                                          HttpServletRequest request) {
        List<ErrorDetail> errors = violationMapper.map(ex.getConstraintViolations());
        if (errors.isEmpty()) {
            errors = List.of(new ErrorDetail("Invalid request."));
        }
        return respond(new HttpException(400, errors), request);
    }

    /**
     * Handles an unreadable request body.
     *
     * @param ex      the exception
     * @param request the current request
     * @return a 400 response
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex,
                                                          HttpServletRequest request) {
        return respond(new HttpException(400, "Malformed request body."), request);
    }

    /**
     * Handles a missing request parameter.
     *
     * @param ex      the exception
     * @param request the current request
     * @return a 400 response with the parameter name as field
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException ex,
                                                                HttpServletRequest request) {
        return respond(new HttpException(400, ex.getParameterName(), "Invalid request parameter."), request);
    }

    /**
     * Handles a parameter of the wrong type.
     *
     * @param ex      the exception
     * @param request the current request
     * @return a 400 response with the parameter name as field
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                            HttpServletRequest request) {
        return respond(new HttpException(400, ex.getName(), "Invalid request parameter."), request);
    }

    /**
     * Handles an unsupported HTTP method.
     *
     * @param ex      the exception
     * @param request the current request
     * @return a 405 response
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                                  HttpServletRequest request) {
        return respond(new HttpException(405, "Method not allowed."), request);
    }

    /**
     * Handles an unknown resource.
     *
     * @param ex      the exception
     * @param request the current request
     * @return a 404 response
     */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ErrorResponse> handleNotFound(Exception ex, HttpServletRequest request) {
        return respond(new HttpException(404, "Resource not found."), request);
    }

    /**
     * Handles every other exception. The original message is logged but never returned.
     *
     * @param ex      the exception
     * @param request the current request
     * @return a 500 response with a generic message
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error, traceId={}", traceIdProvider.getTraceId(), ex);
        return respond(new HttpException(500, "Internal server error."), request);
    }

    private ResponseEntity<ErrorResponse> respond(HttpException ex, HttpServletRequest request) {
        ErrorResponse body = ErrorResponse.of(ex, request.getRequestURI(), traceIdProvider.getTraceId());
        return ResponseEntity.status(ex.getStatusCode()).body(body);
    }
}
