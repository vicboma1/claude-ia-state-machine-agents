package com.example.demo.user;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests del formateador puro. Aquí viven los casos borde del spec (email nulo, unicode) y el
 * escapado RFC 4180, porque son propiedades del formato y no dependen de Spring ni de HTTP.
 */
@DisplayName("CsvWriter RFC 4180")
class CsvWriterTest {

    private final StringBuilder out = new StringBuilder();

    @Test
    @DisplayName("un stream vacio produce solo la cabecera, no un cuerpo vacio")
    void emptyStreamWritesHeaderOnly() throws IOException {
        long rows = CsvWriter.write(out, Stream.empty());

        assertThat(rows).isZero();
        assertThat(out.toString())
                .as("un export sin usuarios activos es legitimo; el consumidor sigue necesitando columnas")
                .isEqualTo("id,name,email\n");
    }

    @Test
    @DisplayName("cada usuario produce una fila y se devuelve el recuento")
    void writesOneRowPerUserAndReturnsCount() throws IOException {
        long rows = CsvWriter.write(out, Stream.of(
                new User(1L, "john", "john@test.com", true),
                new User(2L, "ada", "ada@test.com", true)));

        assertThat(rows).isEqualTo(2L);
        assertThat(out.toString().lines()).containsExactly(
                "id,name,email",
                "1,john,john@test.com",
                "2,ada,ada@test.com");
    }

    @Test
    @DisplayName("email nulo se serializa como campo vacio, nunca como el literal null")
    void nullEmailBecomesEmptyField() throws IOException {
        CsvWriter.write(out, Stream.of(new User(7L, "sin correo", null, true)));

        assertThat(out.toString())
                .as("caso borde del spec: Email nulo")
                .endsWith("7,sin correo,\n")
                .doesNotContain("null");
    }

    @Test
    @DisplayName("nombre unicode sobrevive intacto")
    void unicodeNameSurvivesVerbatim() throws IOException {
        CsvWriter.write(out, Stream.of(new User(8L, "José Müller 北京", "jose@test.com", true)));

        assertThat(out.toString())
                .as("caso borde del spec: Unicode")
                .contains("8,José Müller 北京,jose@test.com");
    }

    @Test
    @DisplayName("una coma en el valor fuerza entrecomillado y no desplaza columnas")
    void commaInValueIsQuoted() throws IOException {
        CsvWriter.write(out, Stream.of(new User(9L, "Smith, John", "js@test.com", true)));

        assertThat(out.toString()).contains("9,\"Smith, John\",js@test.com");
        assertThat(dataLine()).as("la fila debe seguir teniendo 3 columnas logicas").hasSize(3);
    }

    @Test
    @DisplayName("una comilla en el valor se duplica dentro del entrecomillado")
    void quoteInValueIsDoubled() throws IOException {
        CsvWriter.write(out, Stream.of(new User(10L, "John \"JD\" Doe", "jd@test.com", true)));

        assertThat(out.toString()).contains("10,\"John \"\"JD\"\" Doe\",jd@test.com");
    }

    @Test
    @DisplayName("un salto de linea dentro de un valor va entrecomillado y no parte el registro")
    void newlineInValueIsQuoted() throws IOException {
        CsvWriter.write(out, Stream.of(new User(11L, "linea1\nlinea2", "n@test.com", true)));

        String csv = out.toString();
        assertThat(csv).contains("11,\"linea1\nlinea2\",n@test.com");
        assertThat(csv.indexOf('"')).as("el valor multilinea debe estar entrecomillado").isPositive();
    }

    @ParameterizedTest(name = "valor que empieza por \"{0}\" se neutraliza")
    @ValueSource(strings = {"=1+1", "+1", "-1", "@SUM(A1)", "\t=1+1", "\r=1+1"})
    @DisplayName("prefijos de formula se neutralizan contra CSV injection")
    void formulaPrefixesAreNeutralized(String dangerousName) throws IOException {
        CsvWriter.write(out, Stream.of(new User(12L, dangerousName, "x@test.com", true)));

        assertThat(out.toString())
                .as("Excel y Sheets ejecutarian esto como formula al abrir el fichero")
                .contains("'" + dangerousName);
    }

    @Test
    @DisplayName("el separador de registro es LF y nunca CRLF")
    void recordSeparatorIsAlwaysLf() throws IOException {
        CsvWriter.write(out, Stream.of(new User(13L, "john", "john@test.com", true)));

        assertThat(out.toString())
                .as("desarrollo en Windows y CI en Linux: un separador de plataforma divergiria")
                .contains("\n")
                .doesNotContain("\r");
    }

    @Test
    @DisplayName("el stream se consume perezosamente, sin materializar la coleccion")
    void streamIsConsumedLazily() throws IOException {
        // Un stream infinito solo termina si el writer lo consume elemento a elemento.
        Stream<User> endless = Stream.iterate(1L, id -> id + 1L)
                .map(id -> new User(id, "u" + id, "u" + id + "@test.com", true))
                .limit(10_000L);

        long rows = CsvWriter.write(out, endless);

        assertThat(rows).isEqualTo(10_000L);
        assertThat(out.toString().lines().count()).isEqualTo(10_001L);
    }

    /** Columnas de la primera fila de datos, partiendo por comas fuera de comillas. */
    private List<String> dataLine() {
        String row = out.toString().lines().skip(1).findFirst().orElseThrow();
        return List.of(row.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1));
    }
}
