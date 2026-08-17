package com.example.demo.user;

import java.io.IOException;
import java.util.stream.Stream;

/**
 * Serializador CSV puro: sin Spring, sin HTTP, sin estado.
 *
 * <p>Escribe incrementalmente sobre un {@link Appendable} y consume el {@link Stream} fila a
 * fila, de modo que el uso de memoria es constante e independiente del número de usuarios. Eso
 * es lo que hace posible el requisito de streaming del spec: nada aquí acumula la salida.
 */
final class CsvWriter {

    /** Orden de columnas: es contrato con los consumidores, que parsean por posición. */
    static final String HEADER = "id,name,email";

    /**
     * Separador de registro explícito y fijo.
     *
     * <p>NO se usa {@code System.lineSeparator()}: el desarrollo es en Windows y el CI en Linux,
     * y un separador dependiente de plataforma haría que la salida difiriese entre entornos.
     * RFC 4180 nombra CRLF, pero LF es universalmente aceptado por Excel, Sheets y todo parser
     * serio, y es determinista. Los saltos de línea dentro de un valor van entrecomillados.
     */
    private static final char RECORD_SEPARATOR = '\n';

    private static final char DELIMITER = ',';
    private static final char QUOTE = '"';

    private CsvWriter() {
    }

    /**
     * Escribe la cabecera y una fila por usuario.
     *
     * <p>Si el stream está vacío escribe solo la cabecera: un export sin usuarios activos es un
     * resultado legítimo, no un error, y el consumidor necesita las columnas igualmente.
     *
     * @return número de filas de datos escritas (sin contar la cabecera)
     */
    static long write(Appendable out, Stream<User> users) throws IOException {
        out.append(HEADER).append(RECORD_SEPARATOR);

        long rows = 0L;
        // Iterador explícito en lugar de forEach: forEach no puede propagar IOException.
        for (var it = users.iterator(); it.hasNext(); ) {
            appendRow(out, it.next());
            rows++;
        }
        return rows;
    }

    private static void appendRow(Appendable out, User user) throws IOException {
        // El id es un long: no puede contener delimitador ni comillas, así que va sin escapar.
        out.append(Long.toString(user.id())).append(DELIMITER)
                .append(escape(user.name())).append(DELIMITER)
                .append(escape(user.email()))
                .append(RECORD_SEPARATOR);
    }

    /**
     * Escapado RFC 4180 más neutralización de fórmulas.
     *
     * <p>Un null se convierte en campo vacío, nunca en el literal "null" (caso borde del spec).
     */
    private static String escape(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String value = neutralizeFormula(raw);
        if (needsQuoting(value)) {
            return QUOTE + value.replace("\"", "\"\"") + QUOTE;
        }
        return value;
    }

    private static boolean needsQuoting(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == DELIMITER || c == QUOTE || c == '\n' || c == '\r') {
                return true;
            }
        }
        return false;
    }

    /**
     * Defensa contra CSV injection.
     *
     * <p>Un valor que empieza por {@code = + - @}, tabulador o CR es interpretado como fórmula
     * al abrir el fichero en Excel o Sheets, lo que es un vector real de ejecución en la máquina
     * de quien abre el export. Prefijar con apóstrofo lo fuerza a texto.
     */
    private static String neutralizeFormula(String value) {
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}
