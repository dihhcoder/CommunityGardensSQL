package com.garden.planting.common;

import java.util.List;
import org.springframework.http.HttpStatus;

/** Someone saved a newer revision after this record was loaded. */
public class StaleRevisionException extends ApiException {

    private static final long serialVersionUID = 1L;

    public StaleRevisionException(String message) {
        super(message, List.of());
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.CONFLICT;
    }

    @Override
    public String kind() {
        return "stale";
    }
}
