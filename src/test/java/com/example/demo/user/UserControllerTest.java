package com.example.demo.user;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Slice web de {@link UserController}: rutado, negociación de contenido y cabeceras de descarga.
 *
 * <p>El handler devuelve {@code StreamingResponseBody}, así que la petición arranca un
 * procesamiento asíncrono y el cuerpo solo existe tras {@code asyncDispatch}. Aserciones sobre el
 * resultado inicial verían un cuerpo vacío.
 */
@WebMvcTest(UserController.class)
@DisplayName("GET /api/users/export web contract")
class UserControllerTest {

    private static final String CSV = "id,name,email\n7,ada,ada@example.test\n";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserService userService;

    @Test
    @DisplayName("el endpoint responde 200 en su ruta mapeada")
    void respondsWithHttp200OnItsMappedPath() throws Exception {
        stubServiceWriting(CSV);

        mockMvc.perform(asyncDispatch(startExport()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("el cuerpo es exactamente lo que el servicio escribio en el sink")
    void bodyIsWhatTheServiceWrote() throws Exception {
        stubServiceWriting(CSV);

        mockMvc.perform(asyncDispatch(startExport()))
                .andExpect(content().string(CSV));
    }

    @Test
    @DisplayName("se sirve como text/csv en UTF-8, no como text/plain ni JSON")
    void servesTextCsvInUtf8() throws Exception {
        stubServiceWriting(CSV);

        mockMvc.perform(asyncDispatch(startExport()))
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("text/csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE,
                        org.hamcrest.Matchers.containsString("charset=UTF-8")));
    }

    @Test
    @DisplayName("se ofrece como descarga con nombre de fichero")
    void offersDownloadWithFilename() throws Exception {
        stubServiceWriting(CSV);

        mockMvc.perform(asyncDispatch(startExport()))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"users.csv\""));
    }

    @Test
    @DisplayName("el contenido unicode sobrevive al viaje HTTP en UTF-8")
    void unicodeSurvivesTheHttpRoundTrip() throws Exception {
        String unicodeCsv = "id,name,email\n1,José Müller 北京,jose@test.com\n";
        stubServiceWriting(unicodeCsv);

        MvcResult result = mockMvc.perform(asyncDispatch(startExport())).andReturn();

        assertUtf8Body(result, unicodeCsv);
    }

    @Test
    @DisplayName("el controller delega en UserService una sola vez")
    void delegatesToUserServiceExactlyOnce() throws Exception {
        stubServiceWriting(CSV);

        mockMvc.perform(asyncDispatch(startExport())).andExpect(status().isOk());

        verify(userService).writeUsersCsv(any());
    }

    @Test
    @DisplayName("una ruta no mapeada devuelve 404 y nunca toca el servicio")
    void unmappedPathReturnsNotFoundAndNeverTouchesService() throws Exception {
        mockMvc.perform(get("/api/users/export-does-not-exist"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(userService);
    }

    /** Lanza la petición y comprueba que arrancó el procesamiento asíncrono. */
    private MvcResult startExport() throws Exception {
        return mockMvc.perform(get("/api/users/export"))
                .andExpect(request().asyncStarted())
                .andReturn();
    }

    /** El servicio escribe en el {@link Appendable} que le pasa el controller. */
    private void stubServiceWriting(String csv) throws Exception {
        given(userService.writeUsersCsv(any())).willAnswer(invocation -> {
            Appendable sink = invocation.getArgument(0);
            sink.append(csv);
            return (long) csv.lines().count() - 1L;
        });
    }

    private static void assertUtf8Body(MvcResult result, String expected) throws Exception {
        String body = new String(result.getResponse().getContentAsByteArray(),
                java.nio.charset.StandardCharsets.UTF_8);
        org.assertj.core.api.Assertions.assertThat(body)
                .as("bytes decodificados como UTF-8 deben reproducir el original")
                .isEqualTo(expected);
    }
}
