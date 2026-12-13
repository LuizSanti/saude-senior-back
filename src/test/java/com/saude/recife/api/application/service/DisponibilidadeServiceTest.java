package com.saude.recife.api.application.service;

import com.saude.recife.api.application.port.output.AgendamentoPort;
import com.saude.recife.api.application.port.output.ClinicaPort;
import com.saude.recife.api.application.port.output.DisponibilidadePort;
import com.saude.recife.api.application.port.output.EspecialidadePort;
import com.saude.recife.api.application.port.output.ProfissionalPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.domain.exception.DisponibilidadeInvalidaException;
import com.saude.recife.api.domain.exception.AcessoDisponibilidadeNegadoException;
import com.saude.recife.api.domain.exception.ConflitoDisponibilidadeException;
import com.saude.recife.api.domain.exception.DisponibilidadeNaoEncontradaException;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import com.saude.recife.api.domain.model.Clinica;
import com.saude.recife.api.domain.model.Disponibilidade;
import com.saude.recife.api.domain.model.Especialidade;
import com.saude.recife.api.domain.model.Profissional;
import com.saude.recife.api.domain.model.TipoUsuario;
import com.saude.recife.api.domain.model.Usuario;
import org.junit.jupiter.api.Test;
import com.saude.recife.api.domain.model.DisponibilidadeConsulta;

import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DisponibilidadeServiceTest {

    @Test
    void returnsAvailableSchedulesDirectlyFromRepositoryQuery() {

        DisponibilidadePort disponibilidadePort =
                mock(DisponibilidadePort.class);

        AgendamentoPort agendamentoPort =
                mock(AgendamentoPort.class);

        ZoneId zoneId = ZoneId.of("America/Recife");

        LocalDate data =
                LocalDate.now(zoneId).plusDays(1);

        DisponibilidadeConsulta disponibilidade =
                new DisponibilidadeConsulta(
                        1L,
                        data,
                        LocalTime.of(9, 0),
                        LocalTime.of(9, 30),
                        2L,
                        "Clínica Saúde",
                        3L,
                        "Dr. João",
                        4L,
                        "Cardiologia",
                        false
                );

        when(disponibilidadePort.consultar(
                data,
                2L,
                4L,
                3L,
                false
        )).thenReturn(List.of(disponibilidade));

        DisponibilidadeService service =
                new DisponibilidadeService(
                        disponibilidadePort,
                        agendamentoPort,
                        mock(ProfissionalPort.class),
                        mock(UsuarioPort.class),
                        mock(ClinicaPort.class),
                        mock(EspecialidadePort.class),
                        zoneId
                );

        var resultado = service.consultar(
                data,
                2L,
                4L,
                3L
        );

        assertEquals(
                List.of(disponibilidade),
                resultado
        );

        verify(disponibilidadePort).consultar(
                data,
                2L,
                4L,
                3L,
                false
        );

        verifyNoInteractions(agendamentoPort);
    }

    @Test
    void splitsAvailabilityPeriodIntoThirtyMinuteAppointments() {
        Fixture fixture = fixture();
        LocalDate data = LocalDate.now(fixture.zoneId()).plusDays(1);
        when(fixture.disponibilidadePort().existeSobreposicao(
                1L, data, LocalTime.of(7, 0), LocalTime.of(12, 0)
        )).thenReturn(false);
        when(fixture.agendamentoPort().existeConflitoProfissional(
                eq(1L),
                eq(data.atTime(7, 0).atZone(fixture.zoneId()).toOffsetDateTime()),
                eq(data.atTime(12, 0).atZone(fixture.zoneId()).toOffsetDateTime())
        )).thenReturn(false);
        when(fixture.disponibilidadePort().salvarTodas(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<Disponibilidade> result = fixture.service().criarParaProfissional(
                2L,
                3L,
                data,
                LocalTime.of(7, 0),
                LocalTime.of(12, 0),
                "medico@example.test"
        );

        assertEquals(10, result.size());
        assertEquals(LocalTime.of(7, 0), result.get(0).getHoraInicio());
        assertEquals(LocalTime.of(7, 30), result.get(0).getHoraFim());
        assertEquals(LocalTime.of(11, 30), result.get(9).getHoraInicio());
        assertEquals(LocalTime.of(12, 0), result.get(9).getHoraFim());
    }

    @Test
    void rejectsAvailabilityPeriodNotDivisibleByThirtyMinutes() {
        Fixture fixture = fixture();

        assertThrows(
                DisponibilidadeInvalidaException.class,
                () -> fixture.service().criarParaProfissional(
                        2L,
                        3L,
                        LocalDate.now(fixture.zoneId()).plusDays(1),
                        LocalTime.of(7, 0),
                        LocalTime.of(12, 15),
                        "medico@example.test"
                )
        );

        verify(fixture.disponibilidadePort(), org.mockito.Mockito.never())
                .salvarTodas(anyList());
    }

    @Test
    void rejectsAvailabilityForUnassociatedClinicSpecialtyOrProfessional() {
        Fixture fixture = fixture();
        when(fixture.profissionalPort().estaVinculadoAClinica(1L, 2L))
                .thenReturn(false);

        assertThrows(
                DisponibilidadeInvalidaException.class,
                () -> fixture.service().criarParaProfissional(
                        2L,
                        3L,
                        LocalDate.now(fixture.zoneId()).plusDays(1),
                        LocalTime.of(7, 0),
                        LocalTime.of(12, 0),
                        "medico@example.test"
                )
        );

        verify(fixture.disponibilidadePort(), org.mockito.Mockito.never())
                .salvarTodas(anyList());
    }

    @Test
    void rejectsOverlappingSlotsBeforePersisting() {
        Fixture f = fixture();
        LocalDate data = LocalDate.now(f.zoneId()).plusDays(1);
        when(f.disponibilidadePort().existeSobreposicao(1L, data,
                LocalTime.of(9, 0), LocalTime.of(9, 30))).thenReturn(true);
        assertThrows(ConflitoDisponibilidadeException.class, () -> cadastrar(f, 1L, data,
                LocalTime.of(9, 0), LocalTime.of(9, 30), "medico@example.test"));
        verify(f.disponibilidadePort(), never()).salvarTodas(anyList());
    }

    @Test
    void rejectsPastReversedAndFractionalPeriods() {
        Fixture f = fixture();
        LocalDate amanha = LocalDate.now(f.zoneId()).plusDays(1);
        assertThrows(DisponibilidadeInvalidaException.class, () -> cadastrar(f, 1L,
                amanha.minusDays(2), LocalTime.of(9, 0), LocalTime.of(9, 30), "medico@example.test"));
        assertThrows(DisponibilidadeInvalidaException.class, () -> cadastrar(f, 1L,
                amanha, LocalTime.of(9, 30), LocalTime.of(9, 0), "medico@example.test"));
        assertThrows(DisponibilidadeInvalidaException.class, () -> cadastrar(f, 1L,
                amanha, LocalTime.of(9, 0), LocalTime.of(9, 30, 1), "medico@example.test"));
        verify(f.disponibilidadePort(), never()).salvarTodas(anyList());
    }

    @Test
    void rejectsMissingSpecialtyAndClinicOffering() {
        Fixture f = fixture();
        LocalDate data = LocalDate.now(f.zoneId()).plusDays(1);
        when(f.profissionalPort().possuiEspecialidade(1L, 3L)).thenReturn(false);
        assertThrows(DisponibilidadeInvalidaException.class, () -> cadastrar(f, 1L, data,
                LocalTime.of(9, 0), LocalTime.of(9, 30), "medico@example.test"));
        when(f.profissionalPort().possuiEspecialidade(1L, 3L)).thenReturn(true);
        when(f.clinicaPort().ofereceEspecialidade(2L, 3L)).thenReturn(false);
        assertThrows(DisponibilidadeInvalidaException.class, () -> cadastrar(f, 1L, data,
                LocalTime.of(9, 0), LocalTime.of(9, 30), "medico@example.test"));
        verify(f.disponibilidadePort(), never()).salvarTodas(anyList());
    }

    @Test
    void forbidsProfessionalFromCreatingAnotherProfessionalsSlot() {
        Fixture f = fixture();
        assertThrows(AcessoDisponibilidadeNegadoException.class, () -> cadastrar(f, 99L,
                LocalDate.now(f.zoneId()).plusDays(1), LocalTime.of(9, 0), LocalTime.of(9, 30),
                "medico@example.test"));
        verify(f.disponibilidadePort(), never()).salvarTodas(anyList());
    }

    @Test
    void allowsAdminToCreateSlotForActiveProfessional() {
        Fixture f = fixture();
        when(f.usuarioPort().buscarPorEmail("admin@example.test")).thenReturn(Optional.of(
                usuario(20L, "admin@example.test", TipoUsuario.ADMIN)));
        when(f.usuarioPort().buscarPorId(10L)).thenReturn(Optional.of(
                usuario(10L, "medico@example.test", TipoUsuario.PROFISSIONAL)));
        when(f.profissionalPort().buscarPorId(1L)).thenReturn(Optional.of(
                new Profissional(1L, "123", "CRM", "123", "PE", true, 10L)));
        when(f.disponibilidadePort().salvarTodas(anyList())).thenAnswer(inv -> inv.getArgument(0));
        var resultado = cadastrar(f, 1L, LocalDate.now(f.zoneId()).plusDays(1),
                LocalTime.of(9, 0), LocalTime.of(10, 0), "admin@example.test");
        assertEquals(2, resultado.size());
        assertEquals(1L, resultado.get(0).getIdProfissional());
    }

    @Test
    void rejectsPatientFromWritingAvailability() {
        Fixture f = fixture();
        when(f.usuarioPort().buscarPorEmail("paciente@example.test")).thenReturn(Optional.of(
                usuario(30L, "paciente@example.test", TipoUsuario.PACIENTE)));
        assertThrows(AcessoDisponibilidadeNegadoException.class, () -> cadastrar(f, 1L,
                LocalDate.now(f.zoneId()).plusDays(1), LocalTime.of(9, 0), LocalTime.of(9, 30),
                "paciente@example.test"));
        assertThrows(AcessoDisponibilidadeNegadoException.class,
                () -> f.service().inativar(10L, "paciente@example.test"));
        verifyNoInteractions(f.disponibilidadePort());
    }

    @Test
    void blocksDeactivationWhenAnyBookingOverlaps() {
        Fixture f = fixture();
        Disponibilidade d = horario(f, 1L, true);
        when(f.disponibilidadePort().buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(d));
        when(f.agendamentoPort().existeAgendamentoNoPeriodo(1L,
                d.getData().atTime(d.getHoraInicio()).atZone(f.zoneId()).toOffsetDateTime(),
                d.getData().atTime(d.getHoraFim()).atZone(f.zoneId()).toOffsetDateTime())).thenReturn(true);
        assertThrows(ConflitoDisponibilidadeException.class,
                () -> f.service().inativar(10L, "medico@example.test"));
        verify(f.disponibilidadePort(), never()).salvar(any());
    }

    @Test
    void deactivatesOwnUnbookedSlotWithoutDeletingIt() {
        Fixture f = fixture();
        Disponibilidade d = horario(f, 1L, true);
        when(f.disponibilidadePort().buscarPorIdComBloqueio(10L)).thenReturn(Optional.of(d));
        f.service().inativarDoProfissional(10L, "medico@example.test");
        var captor = ArgumentCaptor.forClass(Disponibilidade.class);
        verify(f.disponibilidadePort()).salvar(captor.capture());
        assertEquals(10L, captor.getValue().getId());
        assertFalse(captor.getValue().isAtivo());
        assertEquals(d.getData(), captor.getValue().getData());
    }

    @Test
    void rejectsDeactivationOfAnotherProfessionalsSlot() {
        Fixture f = fixture();
        when(f.disponibilidadePort().buscarPorIdComBloqueio(10L))
                .thenReturn(Optional.of(horario(f, 99L, true)));
        assertThrows(AcessoDisponibilidadeNegadoException.class,
                () -> f.service().inativar(10L, "medico@example.test"));
        verify(f.disponibilidadePort(), never()).salvar(any());
    }

    @Test
    void allowsAdminToDeactivateAndTreatsInactiveSlotAsIdempotent() {
        Fixture f = fixture();
        when(f.usuarioPort().buscarPorEmail("admin@example.test")).thenReturn(Optional.of(
                usuario(20L, "admin@example.test", TipoUsuario.ADMIN)));
        when(f.disponibilidadePort().buscarPorIdComBloqueio(10L))
                .thenReturn(Optional.of(horario(f, 99L, true)), Optional.of(horario(f, 99L, false)));
        f.service().inativar(10L, "admin@example.test");
        f.service().inativar(10L, "admin@example.test");
        verify(f.disponibilidadePort()).salvar(any());
    }

    @Test
    void missingSlotCannotBeDeactivated() {
        Fixture f = fixture();
        when(f.disponibilidadePort().buscarPorIdComBloqueio(10L)).thenReturn(Optional.empty());
        assertThrows(DisponibilidadeNaoEncontradaException.class,
                () -> f.service().inativar(10L, "medico@example.test"));
    }

    private List<Disponibilidade> cadastrar(Fixture f, Long id, LocalDate data,
            LocalTime inicio, LocalTime fim, String email) {
        return f.service().cadastrar(id, 2L, 3L, data, inicio, fim, email);
    }

    private Disponibilidade horario(Fixture f, Long profissionalId, boolean ativo) {
        return new Disponibilidade(10L, profissionalId, 2L, 3L,
                LocalDate.now(f.zoneId()).plusDays(1), LocalTime.of(9, 0), LocalTime.of(9, 30), ativo);
    }

    private Usuario usuario(Long id, String email, TipoUsuario tipo) {
        return new Usuario(id, "Teste", email, "hash", null, tipo, true, LocalDateTime.now());
    }

    private Fixture fixture() {
        DisponibilidadePort disponibilidadePort = mock(DisponibilidadePort.class);
        AgendamentoPort agendamentoPort = mock(AgendamentoPort.class);
        ProfissionalPort profissionalPort = mock(ProfissionalPort.class);
        UsuarioPort usuarioPort = mock(UsuarioPort.class);
        ClinicaPort clinicaPort = mock(ClinicaPort.class);
        EspecialidadePort especialidadePort = mock(EspecialidadePort.class);
        ZoneId zoneId = ZoneId.of("America/Recife");

        when(usuarioPort.buscarPorEmail("medico@example.test"))
                .thenReturn(Optional.of(new Usuario(
                        10L,
                        "Médico",
                        "medico@example.test",
                        "hash",
                        null,
                        TipoUsuario.PROFISSIONAL,
                        true,
                        LocalDateTime.now()
                )));
        when(profissionalPort.buscarPorUsuario(10L))
                .thenReturn(Optional.of(new Profissional(
                        1L, "123", "CRM", "123", "PE", true, 10L
                )));
        when(clinicaPort.buscarPorId(2L))
                .thenReturn(Optional.of(new Clinica(
                        2L, "Clínica", null, null, null, null, null, null, null, null, true
                )));
        when(especialidadePort.buscarPorId(3L))
                .thenReturn(Optional.of(new Especialidade(
                        3L, "Cardiologia", null, true
                )));
        when(profissionalPort.estaVinculadoAClinica(1L, 2L))
                .thenReturn(true);
        when(profissionalPort.possuiEspecialidade(1L, 3L))
                .thenReturn(true);
        when(clinicaPort.ofereceEspecialidade(2L, 3L))
                .thenReturn(true);

        return new Fixture(
                new DisponibilidadeService(
                        disponibilidadePort,
                        agendamentoPort,
                        profissionalPort,
                        usuarioPort,
                        clinicaPort,
                        especialidadePort,
                        zoneId
                ),
                disponibilidadePort,
                agendamentoPort,
                profissionalPort,
                usuarioPort,
                clinicaPort,
                especialidadePort,
                zoneId
        );
    }

    private record Fixture(
            DisponibilidadeService service,
            DisponibilidadePort disponibilidadePort,
            AgendamentoPort agendamentoPort,
            ProfissionalPort profissionalPort,
            UsuarioPort usuarioPort,
            ClinicaPort clinicaPort,
            EspecialidadePort especialidadePort,
            ZoneId zoneId
    ) {
    }
}
