package com.example.demo.user;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIOException;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Tests de {@link UserService}: filtrado de activos, contrato del CSV y gestión del recurso.
 *
 * <p>El repositorio se sustituye por dobles construidos a mano en lugar de mocks: la interfaz
 * tiene un único método, y un doble explícito permite además observar si el stream se cerró,
 * que es precisamente lo que un mock haría incómodo de comprobar.
 */
@DisplayName("UserService export contract")
class UserServiceTest {

    private final StringBuilder out = new StringBuilder();

    @Test
    @DisplayName("el export declara la cabecera id,name,email en ese orden")
    void shouldExportCsv() throws IOException {
        serviceFor(new User(1L, "john", "john@test.com", true)).writeUsersCsv(out);

        assertThat(out.toString().lines().findFirst().orElseThrow())
                .as("los consumidores parsean por posicion, el orden es contrato")
                .isEqualTo("id,name,email");
    }

    @Test
    @DisplayName("solo se exportan los usuarios activos")
    void exportsOnlyActiveUsers() throws IOException {
        long rows = serviceFor(
                new User(1L, "activo", "a@test.com", true),
                new User(2L, "inactivo", "i@test.com", false),
                new User(3L, "otro activo", "o@test.com", true)).writeUsersCsv(out);

        assertThat(rows).as("el inactivo no debe contarse").isEqualTo(2L);
        assertThat(out.toString())
                .contains("1,activo,a@test.com")
                .contains("3,otro activo,o@test.com")
                .doesNotContain("inactivo");
    }

    @Test
    @DisplayName("devuelve el numero de filas escritas, sin contar la cabecera")
    void returnsWrittenRowCount() throws IOException {
        long rows = serviceFor(
                new User(1L, "a", "a@test.com", true),
                new User(2L, "b", "b@test.com", true)).writeUsersCsv(out);

        assertThat(rows).isEqualTo(2L);
        assertThat(out.toString().lines()).hasSize(3);
    }

    @Test
    @DisplayName("sin usuarios activos escribe solo la cabecera y devuelve cero")
    void noActiveUsersWritesHeaderOnly() throws IOException {
        long rows = serviceFor(new User(1L, "inactivo", "i@test.com", false)).writeUsersCsv(out);

        assertThat(rows).isZero();
        assertThat(out.toString()).isEqualTo("id,name,email\n");
    }

    @Test
    @DisplayName("cada fila tiene tantas columnas como la cabecera")
    void everyRowHasSameColumnCountAsHeader() throws IOException {
        serviceFor(
                new User(1L, "a", "a@test.com", true),
                new User(2L, "b", "b@test.com", true)).writeUsersCsv(out);

        List<String> lines = out.toString().lines().toList();
        final int columns = lines.get(0).split(",", -1).length;

        assertThat(lines.subList(1, lines.size()))
                .isNotEmpty()
                .allSatisfy(row -> assertThat(row.split(",", -1)).hasSize(columns));
    }

    @Test
    @DisplayName("el stream del repositorio se cierra en el camino feliz")
    void closesRepositoryStreamOnSuccess() throws IOException {
        AtomicBoolean closed = new AtomicBoolean(false);

        new UserService(closeTracking(closed)).writeUsersCsv(out);

        assertThat(closed).isTrue();
    }

    @Test
    @DisplayName("el stream del repositorio se cierra tambien cuando falla la escritura")
    void closesRepositoryStreamWhenWritingFails() {
        AtomicBoolean closed = new AtomicBoolean(false);
        UserService service = new UserService(closeTracking(closed));

        assertThatIOException()
                .as("el fallo de escritura debe propagarse, no tragarse")
                .isThrownBy(() -> service.writeUsersCsv(explodingSink()));

        assertThat(closed)
                .as("un cursor real quedaria abierto y filtraria la conexion")
                .isTrue();
    }

    @Test
    @DisplayName("un fallo del repositorio se propaga al llamante")
    void propagatesRepositoryFailure() {
        UserService service = new UserService(() -> {
            throw new IllegalStateException("datasource caido");
        });

        assertThat(catchThrowable(() -> service.writeUsersCsv(out)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("datasource caido");
    }

    private static UserRepository closeTracking(AtomicBoolean closed) {
        return () -> Stream.of(new User(1L, "john", "john@test.com", true))
                .onClose(() -> closed.set(true));
    }

    private static UserService serviceFor(User... users) {
        List<User> all = List.of(users);
        return new UserService(() -> all.stream().filter(User::active));
    }

    /** Sink que falla al primer append, para ejercitar el camino de error. */
    private static Appendable explodingSink() {
        return new Appendable() {
            @Override
            public Appendable append(CharSequence csq) throws IOException {
                throw new IOException("disco lleno");
            }

            @Override
            public Appendable append(CharSequence csq, int start, int end) throws IOException {
                throw new IOException("disco lleno");
            }

            @Override
            public Appendable append(char c) throws IOException {
                throw new IOException("disco lleno");
            }
        };
    }
}
