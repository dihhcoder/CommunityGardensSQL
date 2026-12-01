package com.garden.planting.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;

class ApiErrorHandlerTest {

    private final ApiErrorHandler handler = new ApiErrorHandler();

    @Test
    void unreachableDatabaseGivesReadable503() {
        ResponseEntity<Map<String, Object>> r = handler.handleDatabase(
                new CannotCreateTransactionException("Connection refused"));
        assertThat(r.getStatusCode().value()).isEqualTo(503);
        assertThat(r.getBody()).containsEntry("kind", "database");
        assertThat((String) r.getBody().get("error")).contains("Nothing was saved");
    }

    @Test
    void apiExceptionsKeepTheirStatusAndDetails() {
        ResponseEntity<Map<String, Object>> r = handler.handleApi(
                new ValidationException("Not saved.", java.util.List.of("Area is required.")));
        assertThat(r.getStatusCode().value()).isEqualTo(422);
        assertThat(r.getBody()).containsEntry("kind", "validation");
        assertThat(r.getBody().get("details")).isEqualTo(java.util.List.of("Area is required."));
    }
}
