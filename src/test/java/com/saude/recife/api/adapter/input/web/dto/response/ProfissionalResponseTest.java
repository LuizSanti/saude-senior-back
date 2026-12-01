package com.saude.recife.api.adapter.input.web.dto.response;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ProfissionalResponseTest {

    @Test
    void serializationDoesNotExposeCpf() {
        ProfissionalResponse response = new ProfissionalResponse(
                1L,
                "Profissional demonstrativo",
                "CRM",
                "123",
                "PE",
                true,
                true,
                7L
        );

        String json = new ObjectMapper().writeValueAsString(response);

        assertFalse(json.contains("\"cpf\""));
    }
}
