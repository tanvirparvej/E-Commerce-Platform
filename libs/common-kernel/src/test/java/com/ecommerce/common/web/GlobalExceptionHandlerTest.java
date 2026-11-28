package com.ecommerce.common.web;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.exception.BusinessRuleException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void mapsDomainExceptionToRfc7807ProblemDetailWithCorrelationId() {
        MDC.put(CorrelationIdConstants.MDC_KEY, "corr-123");

        ProblemDetail problem = handler.handleDomainException(
                new ResourceNotFoundException("ORDER_NOT_FOUND", "Order 42 does not exist")
        );

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(problem.getDetail()).isEqualTo("Order 42 does not exist");
        assertThat(problem.getProperties())
                .containsEntry("errorCode", "ORDER_NOT_FOUND")
                .containsEntry("correlationId", "corr-123")
                .containsKey("timestamp");
    }

    @Test
    void mapsBusinessRuleExceptionToUnprocessableEntity() {
        ProblemDetail problem = handler.handleDomainException(
                new BusinessRuleException("INSUFFICIENT_STOCK", "Not enough stock")
        );

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY.value());
        assertThat(problem.getProperties()).containsEntry("errorCode", "INSUFFICIENT_STOCK");
    }

    @Test
    void mapsValidationErrorsToFieldErrorsProperty() throws NoSuchMethodException {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "email", "must be a well-formed email address"));
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(null, bindingResult);

        ProblemDetail problem = handler.handleValidation(ex);

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(problem.getProperties()).containsEntry("errorCode", "VALIDATION_ERROR");
        @SuppressWarnings("unchecked")
        Map<String, String> fieldErrors = (Map<String, String>) problem.getProperties().get("fieldErrors");
        assertThat(fieldErrors).containsEntry("email", "must be a well-formed email address");
    }

    @Test
    void masksUnexpectedExceptionDetails() {
        ProblemDetail problem = handler.handleUnexpected(new RuntimeException("SQL credentials leak"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(problem.getDetail()).isEqualTo("An unexpected internal error occurred");
        assertThat(problem.getProperties()).containsEntry("errorCode", "INTERNAL_ERROR");
    }
}
