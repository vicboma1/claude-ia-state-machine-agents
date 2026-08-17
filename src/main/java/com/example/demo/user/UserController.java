package com.example.demo.user;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
public class UserController {

    private static final Logger log = LoggerFactory.getLogger(UserController.class);

    /** Charset explícito: el spec exige UTF-8, y no se deja al default del framework. */
    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private static final String FILENAME = "users.csv";

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping(value = "/api/users/export", produces = "text/csv")
    public ResponseEntity<StreamingResponseBody> exportUsers() {
        StreamingResponseBody body = outputStream -> {
            // Adaptación del borde HTTP al sink del servicio: envolver el stream en un Writer
            // UTF-8. No hay lógica de negocio aquí, el formateo vive en CsvWriter.
            Writer writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
            try {
                userService.writeUsersCsv(writer);
                writer.flush();
            } catch (IOException | RuntimeException e) {
                // La respuesta ya va con 200 y cabeceras enviadas: no se puede convertir en 500.
                // Se registra y se propaga para que el contenedor aborte la conexión, de modo que
                // el cliente vea un error de transporte en vez de un CSV truncado que parece OK.
                log.error("Fallo en mitad del streaming de {}: se aborta la conexion", FILENAME, e);
                throw e;
            }
        };

        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(FILENAME).build().toString())
                .body(body);
    }
}
