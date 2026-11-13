package com.ngogia.eshop.payment.controller;

import com.ngogia.eshop.payment.gateway.PaymentProviderException;
import com.ngogia.eshop.payment.service.PaymentNotFound;
import com.ngogia.eshop.payment.service.RefundConflict;
import com.ngogia.eshop.payment.service.BraintreeCheckoutConflict;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

@RestControllerAdvice
public class PaymentExceptionHandler {
    @ExceptionHandler(PaymentNotFound.class)
    ProblemDetail notFound(PaymentNotFound exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "Payment not found", exception.getMessage(), request);
    }

    @ExceptionHandler(RefundConflict.class)
    ProblemDetail conflict(RefundConflict exception, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, "Refund conflict", exception.getMessage(), request);
    }

    @ExceptionHandler(BraintreeCheckoutConflict.class)
    ProblemDetail checkoutConflict(BraintreeCheckoutConflict exception, HttpServletRequest request) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Sandbox payment declined", exception.getMessage(), request);
    }

    @ExceptionHandler(PaymentProviderException.class)
    ProblemDetail provider(PaymentProviderException exception, HttpServletRequest request) {
        return problem(HttpStatus.BAD_GATEWAY, "Payment provider unavailable", exception.getMessage(), request);
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentNotValidException.class})
    ProblemDetail badRequest(Exception exception, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", exception.getMessage(), request);
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        String correlation = request.getHeader("X-Correlation-ID");
        if (correlation != null) problem.setProperty("correlationId", correlation);
        return problem;
    }
}
