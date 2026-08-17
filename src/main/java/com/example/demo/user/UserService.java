package com.example.demo.user;

import java.io.IOException;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Exporta los usuarios activos en CSV escribiendo directamente sobre {@code out}.
     *
     * <p>La firma es {@code void}-con-sink y no {@code String} de retorno a propósito: devolver la
     * cadena completa obligaría a materializar el export entero en heap y haría estructuralmente
     * imposible el streaming que exige el spec.
     *
     * @return número de filas exportadas, para trazabilidad
     */
    public long writeUsersCsv(Appendable out) throws IOException {
        long startedAt = System.nanoTime();
        try (Stream<User> activeUsers = userRepository.findActive()) {
            long rows = CsvWriter.write(out, activeUsers);
            long elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L;
            // Se registran recuento y duración, nunca las filas: el export contiene PII.
            log.info("Exportados {} usuarios activos en {} ms", rows, elapsedMs);
            return rows;
        } catch (IOException | RuntimeException e) {
            log.error("Fallo la exportacion de usuarios activos tras {} ms",
                    (System.nanoTime() - startedAt) / 1_000_000L, e);
            throw e;
        }
    }
}
