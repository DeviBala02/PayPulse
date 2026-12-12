package com.paypulse.api.exception;

import com.paypulse.api.exception.ApiExceptions.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private ProblemDetail pd(HttpStatus status, String detail) {
        return ProblemDetail.forStatusAndDetail(status, detail);
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException e) { return pd(HttpStatus.NOT_FOUND, e.getMessage()); }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException e) { return pd(HttpStatus.CONFLICT, e.getMessage()); }

    @ExceptionHandler(BadRequestException.class)
    ProblemDetail badRequest(BadRequestException e) { return pd(HttpStatus.BAD_REQUEST, e.getMessage()); }

    @ExceptionHandler(InsufficientFundsException.class)
    ProblemDetail funds(InsufficientFundsException e) { return pd(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage()); }

    @ExceptionHandler(TooManyRequestsException.class)
    ProblemDetail tooMany(TooManyRequestsException e) { return pd(HttpStatus.TOO_MANY_REQUESTS, e.getMessage()); }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail unauthorised(AuthenticationException e) { return pd(HttpStatus.UNAUTHORIZED, "Invalid username or password"); }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail denied(AccessDeniedException e) { return pd(HttpStatus.FORBIDDEN, "You are not allowed to do this"); }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail optimistic(ObjectOptimisticLockingFailureException e) {
        return pd(HttpStatus.CONFLICT, "The record was changed by someone else at the same time. Please retry.");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception e) {
        log.error("Unexpected error", e);
        return pd(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong");
    }
}
