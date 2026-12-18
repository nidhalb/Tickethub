package com.tickethub.exception;

import java.time.LocalDateTime;

public record ApiError(int status, String message, String path, LocalDateTime timestamp) {

    public ApiError(int status, String message, String path) {
        this(status, message, path, LocalDateTime.now());
    }
}
