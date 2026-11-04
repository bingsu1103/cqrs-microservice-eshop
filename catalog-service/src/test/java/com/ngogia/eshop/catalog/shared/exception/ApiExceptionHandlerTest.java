package com.ngogia.eshop.catalog.shared.exception;

import org.axonframework.commandhandling.CommandExecutionException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void mapsUniquenessViolationToConflict() {
        CommandExecutionException exception = new CommandExecutionException(
                "Command failed",
                new CatalogUniquenessException("SKU", "MOUSE-001")
        );

        var response = handler.handleCommandFailure(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail()).contains("SKU already exists");
    }
}
