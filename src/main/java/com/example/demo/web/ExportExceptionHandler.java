package com.example.demo.web;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduce los fallos que ocurren ANTES de que empiece a escribirse el cuerpo de la respuesta.
 *
 * <p>Una vez el streaming ha comenzado, el status 200 y las cabeceras ya viajaron y este handler
 * no puede intervenir: ese caso lo gestiona el propio controller abortando la conexión.
 *
 * <p>Se capturan {@link IOException} y {@link RuntimeException} de forma deliberada en lugar de
 * {@code Exception}: las excepciones de rutado de Spring (ruta no mapeada, recurso inexistente)
 * extienden {@code ServletException}, y capturarlas aquí convertiría un 404 legítimo en un 500.
 */
@RestControllerAdvice
public class ExportExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ExportExceptionHandler.class);

    @ExceptionHandler({IOException.class, RuntimeException.class})
    public ResponseEntity<String> handleExportFailure(Exception e) {
        log.error("Fallo no recuperable atendiendo la peticion", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.TEXT_PLAIN)
                // Mensaje genérico: el detalle va al log, no al cliente.
                .body("Export failed");
    }
}
