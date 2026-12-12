package com.devopshub.common.error;

import org.springframework.http.HttpStatus;

/**
 * Base class for business exceptions. Carries the HTTP status and a stable machine-readable code.
 */
public class DevOpsHubException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public DevOpsHubException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static DevOpsHubException notFound(String message) {
        return new DevOpsHubException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public static DevOpsHubException conflict(String code, String message) {
        return new DevOpsHubException(HttpStatus.CONFLICT, code, message);
    }

    public static DevOpsHubException badRequest(String code, String message) {
        return new DevOpsHubException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static DevOpsHubException forbidden(String message) {
        return new DevOpsHubException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    public static DevOpsHubException unauthorized(String message) {
        return new DevOpsHubException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }

    public static DevOpsHubException unprocessable(String code, String message) {
        return new DevOpsHubException(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }

    public static DevOpsHubException unavailable(String message) {
        return new DevOpsHubException(HttpStatus.SERVICE_UNAVAILABLE, "DOWNSTREAM_UNAVAILABLE", message);
    }
}
