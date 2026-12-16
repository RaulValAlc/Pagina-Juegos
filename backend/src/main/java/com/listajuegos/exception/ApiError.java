package com.listajuegos.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.Map;

/** Formato homogéneo de los errores de la API. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(int status, String message, Map<String, String> errors, OffsetDateTime timestamp) {
    public static ApiError of(int status, String message) {
        return new ApiError(status, message, null, OffsetDateTime.now());
    }
}
