package com.ngogia.eshop.cart.controller;

import com.ngogia.eshop.cart.client.DownstreamServiceUnavailable;
import com.ngogia.eshop.cart.client.InsufficientCartStock;
import com.ngogia.eshop.cart.client.ProductUnavailable;
import com.ngogia.eshop.cart.client.SkuUnavailable;
import com.ngogia.eshop.cart.domain.CartRuleViolation;
import com.ngogia.eshop.cart.repository.CartConcurrentModification;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class CartExceptionHandler {

    @ExceptionHandler({CartRuleViolation.class, ProductUnavailable.class,
            SkuUnavailable.class, InsufficientCartStock.class})
    ProblemDetail conflict(RuntimeException exception, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, "Cart conflict", exception.getMessage(), request);
    }

    @ExceptionHandler(CartConcurrentModification.class)
    ProblemDetail concurrent(CartConcurrentModification exception, HttpServletRequest request) {
        ProblemDetail detail = problem(HttpStatus.CONFLICT, "Concurrent cart modification",
                exception.getMessage(), request);
        detail.setProperty("retryable", true);
        return detail;
    }

    @ExceptionHandler(DownstreamServiceUnavailable.class)
    ProblemDetail unavailable(DownstreamServiceUnavailable exception, HttpServletRequest request) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Dependency unavailable", exception.getMessage(), request);
    }

    @ExceptionHandler({IllegalArgumentException.class, ArithmeticException.class})
    ProblemDetail badRequest(RuntimeException exception, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", exception.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        ProblemDetail detail = problem(HttpStatus.BAD_REQUEST, "Validation failed",
                "One or more request fields are invalid", request);
        Map<String, String> errors = exception.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(error -> error.getField(), error -> error.getDefaultMessage(),
                        (first, ignored) -> first));
        detail.setProperty("errors", errors);
        return detail;
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        String correlationId = request.getHeader("X-Correlation-ID");
        if (correlationId != null) problem.setProperty("correlationId", correlationId);
        return problem;
    }
}
