package com.example.demo.user;

import java.util.List;
import java.util.stream.Stream;

import org.springframework.stereotype.Repository;

/**
 * Implementación provisional en memoria, pensada para ser sustituida por un origen real
 * (JDBC con cursor, JPA con {@code Stream}, etc.) sin tocar {@link UserService}.
 *
 * <p>ATENCIÓN: esto NO satisface el requisito de "soportar grandes volúmenes" del spec — una
 * lista en memoria es justo lo contrario. Lo que sí satisface es la <em>forma</em>: el servicio
 * consume perezosamente un {@link Stream} y nunca materializa el conjunto, así que cambiar de
 * origen es sustituir este bean, no rediseñar la exportación.
 *
 * <p>Los datos son deliberadamente sosos. Los casos borde (email nulo, unicode, comas y comillas
 * en los nombres, inyección de fórmulas) se ejercitan desde los tests con repositorios falsos,
 * que es para lo que existe la interfaz.
 */
@Repository
class InMemoryUserRepository implements UserRepository {

    private static final List<User> USERS = List.of(
            new User(1L, "john", "john@test.com", true),
            new User(2L, "Ada Lovelace", "ada@example.test", true),
            // Unicode: verifica UTF-8 de extremo a extremo, no solo en un test unitario.
            new User(3L, "José Müller", "jose@example.test", true),
            // Inactivo: el filtro de findActive() debe excluirlo.
            new User(4L, "bob", "bob@test.com", false));

    @Override
    public Stream<User> findActive() {
        return USERS.stream().filter(User::active);
    }
}
