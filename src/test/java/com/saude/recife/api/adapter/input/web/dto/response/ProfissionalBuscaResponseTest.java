package com.saude.recife.api.adapter.input.web.dto.response;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProfissionalBuscaResponseTest {

    @Test
    void naoDeveExporDadosPessoais() {

        var response = new ProfissionalBuscaResponse(
                1L,
                "João",
                "CRM",
                "123",
                "PE",
                List.of(
                        new ProfissionalBuscaResponse.VinculoResponse(
                                2L,
                                "Clínica de teste"
                        )
                ),
                List.of()
        );

        String json = new ObjectMapper()
                .writeValueAsString(response);

        assertFalse(json.contains("\"cpf\""));
        assertFalse(json.contains("\"email\""));
        assertFalse(json.contains("\"telefone\""));
        assertFalse(json.contains("\"senhaHash\""));
        assertFalse(json.contains("\"idUsuario\""));

        assertTrue(json.contains("\"clinicas\""));
        assertTrue(json.contains("\"especialidades\""));
    }
}