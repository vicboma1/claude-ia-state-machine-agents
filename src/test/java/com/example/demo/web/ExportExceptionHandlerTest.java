package com.example.demo.web;

import java.io.IOException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios del advice. Se prueba directamente y no a través de MockMvc porque hoy el
 * endpoint de export no puede fallar antes de empezar a escribir: el controller solo construye el
 * cuerpo y lo devuelve. El advice es la red de seguridad para cuando aparezca trabajo previo al
 * streaming (validación de parámetros, autorización, apertura de conexión).
 */
@DisplayName("ExportExceptionHandler")
class ExportExceptionHandlerTest {

    private final ExportExceptionHandler handler = new ExportExceptionHandler();

    @Test
    @DisplayName("un fallo de IO se traduce a 500 en texto plano")
    void ioFailureBecomesInternalServerError() {
        ResponseEntity<String> response = handler.handleExportFailure(new IOException("disco lleno"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.TEXT_PLAIN);
    }

    @Test
    @DisplayName("el cuerpo no filtra el detalle interno del error")
    void bodyDoesNotLeakInternalDetail() {
        ResponseEntity<String> response = handler.handleExportFailure(
                new IllegalStateException("jdbc:postgresql://prod-db:5432 credenciales invalidas"));

        assertThat(response.getBody())
                .as("el detalle va al log, nunca al cliente")
                .isEqualTo("Export failed")
                .doesNotContain("prod-db");
    }
}
