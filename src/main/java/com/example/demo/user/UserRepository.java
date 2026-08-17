package com.example.demo.user;

import java.util.stream.Stream;

/**
 * Origen de datos de usuarios.
 *
 * <p>Devuelve un {@link Stream} y no una {@code List} a propósito: el spec exige streaming y
 * soportar grandes volúmenes, y eso obliga a que las filas se consuman perezosamente sin
 * materializar el conjunto completo en memoria. Una implementación sobre JDBC/JPA debe abrir
 * un cursor y liberarlo en {@link Stream#close()}.
 */
public interface UserRepository {

    /**
     * Usuarios activos, en orden estable de id.
     *
     * <p>El llamante es responsable de cerrar el stream (try-with-resources), porque una
     * implementación real mantiene abiertos un cursor y una conexión.
     */
    Stream<User> findActive();
}
