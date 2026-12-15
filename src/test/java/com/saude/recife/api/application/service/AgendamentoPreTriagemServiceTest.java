package com.saude.recife.api.application.service;

import com.saude.recife.api.application.port.input.*;
import com.saude.recife.api.application.port.output.*;
import com.saude.recife.api.domain.exception.*;
import com.saude.recife.api.domain.model.*;
import com.saude.recife.api.infrastructure.config.AgendamentoConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import java.time.*;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AgendamentoPreTriagemServiceTest {
    private static final String EMAIL = "paciente@example.test";
    private static final ZoneId ZONE = ZoneId.of("America/Recife");
    private final AgendamentoPort agendamento = mock(AgendamentoPort.class);
    private final DisponibilidadePort disponibilidade = mock(DisponibilidadePort.class);
    private final UsuarioPort usuario = mock(UsuarioPort.class);
    private final PacientePort paciente = mock(PacientePort.class);
    private final ProfissionalPort profissional = mock(ProfissionalPort.class);
    private final PreTriagemPort triagem = mock(PreTriagemPort.class);
    private AgendamentoService service;

    @BeforeEach
    void preparar() {
        when(usuario.buscarPorEmail(EMAIL)).thenReturn(Optional.of(new Usuario(
                10L, "Paciente teste", EMAIL, "hash", null, TipoUsuario.PACIENTE,
                true, LocalDateTime.now())));
        when(paciente.buscarPorUsuario(10L)).thenReturn(Optional.of(new Paciente(
                5L, "12345678901", LocalDate.of(1950, 1, 1), "F", null, 10L)));
        when(disponibilidade.buscarPorIdComBloqueio(42L)).thenReturn(Optional.of(new Disponibilidade(
                42L, 7L, 8L, 18L, LocalDate.now(ZONE).plusDays(1),
                LocalTime.of(9, 0), LocalTime.of(9, 30), true, false)));
        when(disponibilidade.possuiAssociacoesValidas(42L)).thenReturn(true);
        when(agendamento.salvar(any())).thenReturn(consulta());
        service = new AgendamentoService(agendamento, disponibilidade, usuario,
                paciente, profissional, triagem, ZONE);
    }

    @Test
    void vinculaPreTriagemDoProprioPaciente() {
        when(triagem.buscarPorIdEPaciente(77L, 5L)).thenReturn(Optional.of(preTriagem(null)));
        when(triagem.vincularAgendamento(77L, 5L, 99L)).thenReturn(true);
        ResultadoAgendamento resultado = service.agendar(42L, 77L, EMAIL);
        assertEquals(99L, resultado.agendamento().getId());
        assertEquals(77L, resultado.preTriagemId());
        var ordem = inOrder(agendamento, triagem);
        ordem.verify(triagem).buscarPorIdEPaciente(77L, 5L);
        ordem.verify(agendamento).salvar(any());
        ordem.verify(triagem).vincularAgendamento(77L, 5L, 99L);
    }

    @Test
    void rejeitaPreTriagemInexistenteOuDeOutroPaciente() {
        when(triagem.buscarPorIdEPaciente(77L, 5L)).thenReturn(Optional.empty());
        assertThrows(PreTriagemNaoEncontradaException.class,
                () -> service.agendar(42L, 77L, EMAIL));
        verify(agendamento, never()).salvar(any());
        verify(triagem, never()).vincularAgendamento(any(), any(), any());
    }

    @Test
    void preservaAgendamentoSemPreTriagem() {
        ResultadoAgendamento resultado = service.agendar(42L, null, EMAIL);
        assertEquals(99L, resultado.agendamento().getId());
        assertNull(resultado.preTriagemId());
        verifyNoInteractions(triagem);
    }

    @Test
    void preservaMetodoAntigo() {
        assertEquals(99L, service.agendar(42L, EMAIL).getId());
        verifyNoInteractions(triagem);
    }

    @Test
    void informaVinculoAoListar() {
        when(agendamento.listarPorPaciente(5L, false)).thenReturn(List.of(consulta()));
        when(triagem.buscarIdPorAgendamentoEPaciente(99L, 5L)).thenReturn(Optional.of(77L));
        var lista = service.listarMeusComPreTriagem(EMAIL, false);
        assertEquals(1, lista.size());
        assertEquals(77L, lista.get(0).preTriagemId());
    }

    @Test
    void informaNullAoListarConsultaSemVinculo() {
        when(agendamento.listarPorPaciente(5L, false)).thenReturn(List.of(consulta()));
        when(triagem.buscarIdPorAgendamentoEPaciente(99L, 5L)).thenReturn(Optional.empty());
        assertNull(service.listarMeusComPreTriagem(EMAIL, false).get(0).preTriagemId());
    }

    @Test
    void listaAgendamentosDemonstrativosQuandoSolicitado() {
        when(agendamento.listarPorPaciente(5L, true)).thenReturn(List.of(consulta()));
        when(triagem.buscarIdPorAgendamentoEPaciente(99L, 5L)).thenReturn(Optional.of(77L));

        assertEquals(1, service.listarMeusComPreTriagem(EMAIL, true).size());
        verify(agendamento).listarPorPaciente(5L, true);
    }

    @Test
    void naoSobrescreveVinculoExistente() {
        when(triagem.buscarPorIdEPaciente(77L, 5L)).thenReturn(Optional.of(preTriagem(88L)));
        assertThrows(PreTriagemJaVinculadaException.class,
                () -> service.agendar(42L, 77L, EMAIL));
        verify(agendamento, never()).salvar(any());
    }

    @Test
    void solicitaRollbackSeAtualizacaoCondicionalFalhar() {
        when(triagem.buscarPorIdEPaciente(77L, 5L)).thenReturn(Optional.of(preTriagem(null)));
        when(triagem.vincularAgendamento(77L, 5L, 99L)).thenReturn(false);
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        TransactionStatus status = mock(TransactionStatus.class);
        when(tm.getTransaction(any())).thenReturn(status);
        AgendamentoUseCase useCase = new AgendamentoConfig().agendamentoUseCase(
                agendamento, disponibilidade, usuario, paciente, profissional, triagem, tm, ZONE.getId());
        assertThrows(PreTriagemJaVinculadaException.class,
                () -> useCase.agendar(42L, 77L, EMAIL));
        verify(agendamento).salvar(any());
        verify(tm).rollback(status);
        verify(tm, never()).commit(any());
    }

    private PreTriagem preTriagem(Long idAgendamento) {
        return new PreTriagem(77L, 5L, "Dor no joelho", "5 dias", 4,
                "60 a 74 anos", List.of(18L), NivelPrioridade.MEDIA,
                "Orientação inicial", OrigemPreTriagem.FALLBACK, idAgendamento,
                OffsetDateTime.now(ZONE));
    }

    private Agendamento consulta() {
        OffsetDateTime inicio = OffsetDateTime.now(ZONE).plusDays(1);
        return new Agendamento(99L, 5L, 7L, 8L, 18L, null, inicio,
                inicio.plusMinutes(30), StatusAgendamento.CONFIRMADO, "ABCDEF123456",
                OffsetDateTime.now(ZONE), null, null, false);
    }
}
