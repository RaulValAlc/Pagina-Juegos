package com.listajuegos.exception;

/** Un servicio externo (RAWG, tiendas...) no está configurado o no responde. */
public class ExternalServiceException extends RuntimeException {
    public ExternalServiceException(String message) {
        super(message);
    }

    public ExternalServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
