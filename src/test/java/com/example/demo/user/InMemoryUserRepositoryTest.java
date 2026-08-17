package com.example.demo.user;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * La implementación provisional en memoria. Se testea porque es el bean que arranca en producción
 * hoy: si su filtro fallase, el endpoint exportaría usuarios inactivos.
 */
@DisplayName("InMemoryUserRepository")
class InMemoryUserRepositoryTest {

    private final InMemoryUserRepository repository = new InMemoryUserRepository();

    @Test
    @DisplayName("findActive excluye a los usuarios inactivos")
    void findActiveExcludesInactiveUsers() {
        try (var users = repository.findActive()) {
            assertThat(users)
                    .isNotEmpty()
                    .allSatisfy(user -> assertThat(user.active())
                            .as("usuario %s no deberia aparecer en un export de activos", user.name())
                            .isTrue());
        }
    }

    @Test
    @DisplayName("findActive devuelve datos utilizables: id positivo y nombre no vacio")
    void findActiveReturnsUsableRows() {
        try (var users = repository.findActive()) {
            assertThat(users).allSatisfy(user -> {
                assertThat(user.id()).isPositive();
                assertThat(user.name()).isNotBlank();
            });
        }
    }

    @Test
    @DisplayName("cada invocacion devuelve un stream nuevo e independiente")
    void eachCallReturnsAFreshStream() {
        List<User> first;
        List<User> second;
        try (var users = repository.findActive()) {
            first = users.toList();
        }
        try (var users = repository.findActive()) {
            second = users.toList();
        }

        assertThat(second)
                .as("un stream ya consumido no debe reutilizarse entre peticiones")
                .isEqualTo(first)
                .isNotEmpty();
    }
}
