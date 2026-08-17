package com.example.demo;

import com.example.demo.user.UserController;
import com.example.demo.user.UserRepository;
import com.example.demo.user.UserService;
import com.example.demo.web.ExportExceptionHandler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke test: el contexto completo debe arrancar sin abrir socket (WebEnvironment.MOCK por
 * defecto) y exponer toda la cadena del export.
 *
 * <p>Es el único test que verifica el component scanning real: el slice {@code @WebMvcTest} no
 * escanea {@code @Service} ni {@code @Repository}, así que sin esto nada garantizaría que el
 * repositorio es inyectable.
 */
@SpringBootTest
@DisplayName("DemoApplication context")
class DemoApplicationTests {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    @DisplayName("el contexto arranca y cablea toda la cadena del export")
    void applicationContextStartsAndWiresUserExportStack() {
        assertThat(applicationContext.getBean(UserController.class)).isNotNull();
        assertThat(applicationContext.getBean(UserService.class)).isNotNull();
        assertThat(applicationContext.getBean(UserRepository.class))
                .as("una implementacion de UserRepository debe ser descubierta como bean")
                .isNotNull();
        assertThat(applicationContext.getBean(ExportExceptionHandler.class))
                .as("el manejo de errores previo al streaming debe estar registrado")
                .isNotNull();
    }
}
