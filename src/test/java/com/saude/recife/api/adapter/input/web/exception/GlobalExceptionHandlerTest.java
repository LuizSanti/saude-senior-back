package com.saude.recife.api.adapter.input.web.exception;

import com.saude.recife.api.domain.exception.PacienteNaoEncontradoParaUsuarioException;
import com.saude.recife.api.domain.exception.HorarioIndisponivelException;
import com.saude.recife.api.domain.exception.ConflitoDisponibilidadeException;
import com.saude.recife.api.domain.exception.AcessoDisponibilidadeNegadoException;
import org.springframework.dao.DataIntegrityViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import com.saude.recife.api.domain.exception.AgendamentoNaoEncontradoException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    @Test
    void missingPatientProfileReturnsNotFoundWithActionableMessage() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        var response = handler.handlePacienteNaoEncontradoParaUsuario(
                new PacienteNaoEncontradoParaUsuarioException(6L)
        );

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(
                "Esta conta nao possui cadastro de paciente vinculado. Cadastre um paciente antes de agendar.",
                response.getBody().get("erro")
        );
    }

    @Test
    void unavailableAppointmentSlotReturnsConflict() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        var response = handler.handleHorarioIndisponivel(
                new HorarioIndisponivelException()
        );

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(
                "Este horário não está disponível para agendamento.",
                response.getBody().get("erro")
        );
    }

    @Test
    void duplicateExamBookingReturnsConflict() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        var response = handler.handleViolacaoIntegridade(
                new DataIntegrityViolationException(
                        "duplicate key violates uq_agendamento_exame_horario_confirmado"
                )
        );

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(
                "Este horário já está ocupado para o exame selecionado.",
                response.getBody().get("erro")
        );
    }

    @Test
    void missingAppointmentReturnsNotFound() {

        GlobalExceptionHandler handler =
                new GlobalExceptionHandler();

        var response =
                handler.handleAgendamentoNaoEncontrado(
                        new AgendamentoNaoEncontradoException(99L)
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                response.getStatusCode()
        );

        assertEquals(
                "Agendamento não encontrado com id: 99",
                response.getBody().get("erro")
        );
    }

    @Test
    void unexpectedExceptionReturnsNeutralInternalServerError() {

        GlobalExceptionHandler handler =
                new GlobalExceptionHandler();

        var response =
                handler.handleErroInesperado(
                        new RuntimeException("erro interno")
                );

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                response.getStatusCode()
        );

        assertEquals(
                "Ocorreu um erro interno. Tente novamente.",
                response.getBody().get("erro")
        );
    }
    @Test
    void disponibilidadeConflitoRetorna409() {
        var response = new GlobalExceptionHandler().handleConflitoDisponibilidade(
                new ConflitoDisponibilidadeException("Conflito"));
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("Conflito", response.getBody().get("erro"));
    }

    @Test
    void disponibilidadeAcessoNegadoRetorna403() {
        var response = new GlobalExceptionHandler().handleAcessoDisponibilidadeNegado(
                new AcessoDisponibilidadeNegadoException());
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void disponibilidadeRestricaoBancoRetorna409() {
        var response = new GlobalExceptionHandler().handleViolacaoIntegridade(
                new DataIntegrityViolationException("ex_disponibilidade_profissional_periodo"));
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }
}
