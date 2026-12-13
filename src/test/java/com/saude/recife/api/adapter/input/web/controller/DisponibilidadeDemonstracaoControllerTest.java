package com.saude.recife.api.adapter.input.web.controller;

import com.saude.recife.api.adapter.input.web.dto.response.DisponibilidadeConsultaResponse;
import com.saude.recife.api.adapter.input.web.mapper.DisponibilidadeWebMapper;
import com.saude.recife.api.application.port.input.DisponibilidadeUseCase;
import com.saude.recife.api.domain.model.DisponibilidadeConsulta;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DisponibilidadeDemonstracaoControllerTest {

    @Test
    void consultaSomenteHorariosDemonstrativos() {
        DisponibilidadeUseCase useCase = mock(DisponibilidadeUseCase.class);
        DisponibilidadeWebMapper mapper = mock(DisponibilidadeWebMapper.class);
        DisponibilidadeController controller =
                new DisponibilidadeController(useCase, mapper);
        LocalDate data = LocalDate.of(2026, 12, 14);
        DisponibilidadeConsulta horario = new DisponibilidadeConsulta(
                7L,
                data,
                LocalTime.of(8, 0),
                LocalTime.of(8, 30),
                1L,
                "Unidade demonstrativa",
                2L,
                "Profissional demonstrativo",
                11L,
                "Fisioterapia",
                true
        );
        DisponibilidadeConsultaResponse responseBody =
                new DisponibilidadeConsultaResponse(
                        7L,
                        data,
                        LocalTime.of(8, 0),
                        LocalTime.of(8, 30),
                        1L,
                        "Unidade demonstrativa",
                        2L,
                        "Profissional demonstrativo",
                        11L,
                        "Fisioterapia",
                        true
                );
        when(useCase.consultar(data, 1L, 11L, null, true))
                .thenReturn(List.of(horario));
        when(mapper.paraConsultaResponse(horario)).thenReturn(responseBody);

        ResponseEntity<List<DisponibilidadeConsultaResponse>> response =
                controller.consultarDemonstracao(data, 1L, 11L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(responseBody), response.getBody());
        verify(useCase).consultar(data, 1L, 11L, null, true);
    }
}
