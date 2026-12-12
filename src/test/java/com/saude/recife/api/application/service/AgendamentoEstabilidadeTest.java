package com.saude.recife.api.application.service;

import com.saude.recife.api.application.port.output.*;
import com.saude.recife.api.domain.exception.*;
import com.saude.recife.api.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AgendamentoEstabilidadeTest {
    final AgendamentoPort ag = mock(AgendamentoPort.class);
    final DisponibilidadePort disp = mock(DisponibilidadePort.class);
    final UsuarioPort usuarios = mock(UsuarioPort.class);
    final PacientePort pacientes = mock(PacientePort.class);
    final ZoneId zona = ZoneId.of("America/Recife");
    final String email = "paciente@example.test";
    final AgendamentoService service = new AgendamentoService(ag, disp, usuarios, pacientes, mock(ProfissionalPort.class), zona);
    @BeforeEach void preparar() {
        when(usuarios.buscarPorEmail(email)).thenReturn(Optional.of(new Usuario(10L,"Paciente",email,"hash",null,TipoUsuario.PACIENTE,true,LocalDateTime.now())));
        when(pacientes.buscarPorUsuario(10L)).thenReturn(Optional.of(new Paciente(5L,"00000000000",LocalDate.of(1950,1,1),null,null,10L)));
        horario(LocalDate.now(zona).plusDays(1), LocalTime.of(9,0), LocalTime.of(9,30));
        when(disp.possuiAssociacoesValidas(42L)).thenReturn(true);
    }
    void horario(LocalDate data, LocalTime inicio, LocalTime fim) {
        when(disp.buscarPorId(42L)).thenReturn(Optional.of(new Disponibilidade(42L,7L,8L,9L,data,inicio,fim,true)));
    }
    Agendamento consulta() {
        var inicio=OffsetDateTime.now(zona).plusDays(1);
        return new Agendamento(99L,5L,7L,8L,9L,null,inicio,inicio.plusMinutes(30),StatusAgendamento.CONFIRMADO,"TESTE1234567",OffsetDateTime.now(zona),null,null);
    }
    @Test void gravaConsultaComPacienteAutenticado() {
        when(ag.salvar(any())).thenAnswer(i -> i.getArgument(0));
        var resultado=service.agendar(42L,email);
        assertEquals(5L,resultado.getIdPaciente()); assertEquals(StatusAgendamento.CONFIRMADO,resultado.getStatus());
        verify(ag).salvar(any());
    }
    @Test void conflitoNaoGrava() {
        when(ag.existeConflitoProfissional(eq(7L),any(),any())).thenReturn(true);
        assertThrows(HorarioIndisponivelException.class, () -> service.agendar(42L,email));
        verify(ag,never()).salvar(any());
    }
    @Test void horarioPassadoNaoGrava() {
        horario(LocalDate.now(zona).minusDays(1),LocalTime.of(9,0),LocalTime.of(9,30));
        assertThrows(HorarioIndisponivelException.class, () -> service.agendar(42L,email));
        verify(ag,never()).salvar(any());
    }
    @Test void horarioInvertidoNaoGrava() {
        horario(LocalDate.now(zona).plusDays(1),LocalTime.of(9,30),LocalTime.of(9,0));
        assertThrows(HorarioIndisponivelException.class, () -> service.agendar(42L,email));
        verify(ag,never()).salvar(any());
    }
    @Test void cancelarConsultaAlheiaNaoGrava() {
        when(ag.buscarPorIdEPaciente(99L,5L)).thenReturn(Optional.empty());
        assertThrows(AgendamentoNaoEncontradoException.class, () -> service.cancelar(99L,email));
        verify(ag,never()).salvar(any());
    }
    @Test void cancelarConsultaPropriaGravaStatusEData() {
        when(ag.buscarPorIdEPaciente(99L,5L)).thenReturn(Optional.of(consulta()));
        when(ag.salvar(any())).thenAnswer(i -> i.getArgument(0));
        var resultado=service.cancelar(99L,email);
        assertEquals(StatusAgendamento.CANCELADO,resultado.getStatus()); assertNotNull(resultado.getCanceladoEm());
        verify(ag).salvar(argThat(a -> a.getStatus()==StatusAgendamento.CANCELADO && a.getCanceladoEm()!=null));
    }
    @Test void listaApenasPorIdPacienteAutenticado() {
        var consulta=consulta(); when(ag.listarPorPaciente(5L)).thenReturn(List.of(consulta));
        assertEquals(List.of(consulta),service.listarMeus(email)); verify(ag).listarPorPaciente(5L);
    }
}
