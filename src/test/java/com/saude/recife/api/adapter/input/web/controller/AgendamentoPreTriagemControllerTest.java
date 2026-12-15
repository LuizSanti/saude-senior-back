package com.saude.recife.api.adapter.input.web.controller;

import com.saude.recife.api.adapter.input.web.exception.GlobalExceptionHandler;
import com.saude.recife.api.adapter.input.web.mapper.AgendamentoWebMapper;
import com.saude.recife.api.application.port.input.*;
import com.saude.recife.api.domain.exception.*;
import com.saude.recife.api.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AgendamentoPreTriagemControllerTest {
    private static final String EMAIL = "paciente@example.test";
    private final AgendamentoUseCase useCase = mock(AgendamentoUseCase.class);
    private final UsernamePasswordAuthenticationToken auth =
            new UsernamePasswordAuthenticationToken(EMAIL, null, List.of());
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.standaloneSetup(new AgendamentoController(useCase,
                new AgendamentoWebMapper())).setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void criaComPreTriagem() throws Exception {
        when(useCase.agendar(42L, 77L, EMAIL)).thenReturn(new ResultadoAgendamento(consulta(), 77L));
        mvc.perform(post("/agendamentos").principal(auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponibilidadeId\":42,\"preTriagemId\":77}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.preTriagemId").value(77));
    }

    @Test
    void criaSemPreTriagem() throws Exception {
        when(useCase.agendar(42L, null, EMAIL)).thenReturn(new ResultadoAgendamento(consulta(), null));
        mvc.perform(post("/agendamentos").principal(auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponibilidadeId\":42}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(99));
        verify(useCase).agendar(42L, null, EMAIL);
    }

    @Test
    void retorna404ParaPreTriagemAlheiaOuInexistente() throws Exception {
        when(useCase.agendar(42L, 77L, EMAIL)).thenThrow(new PreTriagemNaoEncontradaException(77L));
        mvc.perform(post("/agendamentos").principal(auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponibilidadeId\":42,\"preTriagemId\":77}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void retorna409ParaPreTriagemJaVinculada() throws Exception {
        when(useCase.agendar(42L, 77L, EMAIL)).thenThrow(new PreTriagemJaVinculadaException());
        mvc.perform(post("/agendamentos").principal(auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponibilidadeId\":42,\"preTriagemId\":77}"))
                .andExpect(status().isConflict());
    }

    @Test
    void listaComVinculo() throws Exception {
        when(useCase.listarMeusComPreTriagem(EMAIL, false)).thenReturn(List.of(new ResultadoAgendamento(consulta(), 77L)));
        mvc.perform(get("/agendamentos/me").principal(auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].preTriagemId").value(77));
    }

    @Test
    void permiteSolicitarAgendamentosDemonstrativos() throws Exception {
        when(useCase.listarMeusComPreTriagem(EMAIL, true)).thenReturn(List.of());

        mvc.perform(get("/agendamentos/me")
                        .queryParam("demonstrativo", "true")
                        .principal(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        verify(useCase).listarMeusComPreTriagem(EMAIL, true);
    }

    private Agendamento consulta() {
        var inicio = OffsetDateTime.now().plusDays(1);
        return new Agendamento(99L, 5L, 7L, 8L, 18L, null, inicio, inicio.plusMinutes(30),
                StatusAgendamento.CONFIRMADO, "ABCDEF123456", OffsetDateTime.now(), null, null, false);
    }
}
