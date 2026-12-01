package com.garden.planting.common;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Turns exceptions into one JSON shape: {error, kind, details}. */
@RestControllerAdvice
public class ApiErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiErrorHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> handleApi(ApiException e) {
        if (e instanceof ReviewRequiredException review) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("error", e.getMessage());
            map.put("kind", e.kind());
            map.put("details", e.details());
            map.put("confirm", review.confirm());
            return ResponseEntity.status(e.status()).body(map);
        }
        return body(e.status(), e.getMessage(), e.kind(), e.details());
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<Map<String, Object>> handleDuplicate(DuplicateKeyException e) {
        return body(HttpStatus.CONFLICT,
                "That reference was saved by someone else just now. Choose another reference.",
                "duplicate", List.of());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    ResponseEntity<Map<String, Object>> handleBadRequest(Exception e) {
        return body(HttpStatus.BAD_REQUEST,
                "The request could not be read. Check that dates use YYYY-MM-DD and numbers are numeric.",
                "bad_request", List.of());
    }

    /** Also covers failing to open a transaction, e.g. when MySQL is not running. */
    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ResponseEntity<Map<String, Object>> handleDatabase(RuntimeException e) {
        log.error("Database error", e);
        return body(HttpStatus.SERVICE_UNAVAILABLE,
                "The database could not complete the request. Nothing was saved.",
                "database", List.of());
    }

    private static ResponseEntity<Map<String, Object>> body(
            HttpStatus status, String message, String kind, List<String> details) {
        return ResponseEntity.status(status)
                .body(Map.of("error", message, "kind", kind, "details", details));
    }
}
