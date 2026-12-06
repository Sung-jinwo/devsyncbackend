package com.devsync.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Excepción de dominio para los fallos que la API debe reportar con
 * Problem Details. El código y el mensaje provienen del catálogo
 * {@link ErrorCode}, de modo que la respuesta es estable para el cliente.
 */
public final class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(ErrorCode error) {
        super(error.message());
        this.status = error.status();
        this.code = error.code();
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
