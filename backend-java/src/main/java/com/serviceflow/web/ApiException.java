package com.serviceflow.web;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
    public final HttpStatus status;
    public final long retryAfterSeconds;

    public ApiException(HttpStatus status, String detail) {
        this(status, detail, 0);
    }

    public ApiException(HttpStatus status, String detail, long retryAfterSeconds) {
        super(detail);
        this.status = status;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public static ApiException badRequest(String d) { return new ApiException(HttpStatus.BAD_REQUEST, d); }
    public static ApiException unauthorized(String d) { return new ApiException(HttpStatus.UNAUTHORIZED, d); }
    public static ApiException forbidden(String d) { return new ApiException(HttpStatus.FORBIDDEN, d); }
    public static ApiException notFound(String d) { return new ApiException(HttpStatus.NOT_FOUND, d); }
    public static ApiException conflict(String d) { return new ApiException(HttpStatus.CONFLICT, d); }
    public static ApiException unprocessable(String d) { return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, d); }
    public static ApiException tooManyRequests(String d, long retryAfter) { return new ApiException(HttpStatus.TOO_MANY_REQUESTS, d, retryAfter); }
}
