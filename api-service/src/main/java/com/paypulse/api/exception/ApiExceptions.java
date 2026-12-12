package com.paypulse.api.exception;

public final class ApiExceptions {
    private ApiExceptions() {}

    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String m) { super(m); }
    }
    public static class ConflictException extends RuntimeException {
        public ConflictException(String m) { super(m); }
    }
    public static class BadRequestException extends RuntimeException {
        public BadRequestException(String m) { super(m); }
    }
    public static class InsufficientFundsException extends RuntimeException {
        public InsufficientFundsException(String m) { super(m); }
    }
    public static class TooManyRequestsException extends RuntimeException {
        public TooManyRequestsException(String m) { super(m); }
    }
}
