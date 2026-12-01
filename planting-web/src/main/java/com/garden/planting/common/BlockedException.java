package com.garden.planting.common;

import java.util.List;
import org.springframework.http.HttpStatus;

/** The action is not allowed because saved history depends on the record. */
public class BlockedException extends ApiException {

    private static final long serialVersionUID = 1L;

    public BlockedException(String message) {
        super(message, List.of());
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.CONFLICT;
    }

    @Override
    public String kind() {
        return "blocked";
    }
}
