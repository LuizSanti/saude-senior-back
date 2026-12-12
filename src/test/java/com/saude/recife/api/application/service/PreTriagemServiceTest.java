package com.saude.recife.api.application.service;

import com.saude.recife.api.application.port.output.EspecialidadePort;
import com.saude.recife.api.application.port.output.IaTriagemPort;
import com.saude.recife.api.application.port.output.PacientePort;
import com.saude.recife.api.application.port.output.PreTriagemPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.domain.exception.PreTriagemIaIndisponivelException;
import com.saude.recife.api.domain.model.Especialidade;
import com.saude.recife.api.domain.model.NivelPrioridade;
import com.saude.recife.api.domain.model.OrigemPreTriagem;
import com.saude.recife.api.domain.model.Paciente;
import com.saude.recife.api.domain.model.PreTriagem;
import com.saude.recife.api.domain.model.SugestaoPreTriagemIA;
import com.saude.recife.api.domain.model.TipoUsuario;
import com.saude.recife.api.domain.model.Usuario;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PreTriagemServiceTest {

    private static final String EMAIL = "paciente@example.test";
    private static final long ID_PACIENTE = 23L;
    private static final List<Especialidade> CATALOGO = List.of(
            new Especialidade(1L, "Cardiologia", null, true),
            new Especialidade(2L, "Ortopedia", null, true),
            new Especialidade(3L, "Pneumologia", null, true),
            new Especialidade(4L, "Clínica Geral", null, true)
    );

    @Test
    void fallsBackAndPersistsToAuthenticatedPatientWhenIaIsUnavailable() {
        Fixture fixture = fixture();
        when(fixture.iaTriagemPort().sugerir(any(), any()))
                .thenThrow(new PreTriagemIaIndisponivelException());
        when(fixture.preTriagemPort().salvar(any()))
                .thenAnswer(invocation -> salvoComId(invocation.getArgument(0)));

        var resultado = fixture.service().analisar(
                "Dor nas costas há dois dias",
                "dois dias",
                2,
                "60 a 74 anos",
                null,
                EMAIL
        );

        assertEquals(OrigemPreTriagem.FALLBACK, resultado.origem());
        assertEquals(List.of(2L), resultado.especialidades().stream()
                .map(especialidade -> especialidade.id())
                .toList());
        assertTrue(resultado.resumo().contains("Ortopedia"));
        verify(fixture.preTriagemPort()).salvar(any(PreTriagem.class));
    }

    @Test
    void keepsOnlySpecialtiesFromTheCatalogReturnedByIa() {
        Fixture fixture = fixture();
        when(fixture.iaTriagemPort().sugerir(any(), any()))
                .thenReturn(new SugestaoPreTriagemIA(
                        List.of(1L, 999L),
                        NivelPrioridade.MEDIA,
                        "A orientação sugere avaliação cardiológica."
                ));
        when(fixture.preTriagemPort().salvar(any()))
                .thenAnswer(invocation -> salvoComId(invocation.getArgument(0)));

        var resultado = fixture.service().analisar(
                "Palpitações recentes",
                "um dia",
                2,
                "45 a 59 anos",
                null,
                EMAIL
        );

        assertEquals(OrigemPreTriagem.IA, resultado.origem());
        assertEquals(List.of(1L), resultado.especialidades().stream()
                .map(especialidade -> especialidade.id())
                .toList());
    }

    @Test
    void fallsBackWhenIaSuggestsNoExistingSpecialties() {
        Fixture fixture = fixture();
        when(fixture.iaTriagemPort().sugerir(any(), any()))
                .thenReturn(new SugestaoPreTriagemIA(
                        List.of(999L),
                        NivelPrioridade.BAIXA,
                        "Sugestão fora do catálogo."
                ));
        when(fixture.preTriagemPort().salvar(any()))
                .thenAnswer(invocation -> salvoComId(invocation.getArgument(0)));

        var resultado = fixture.service().analisar(
                "Dor no joelho",
                "uma semana",
                2,
                "60 a 74 anos",
                null,
                EMAIL
        );

        assertEquals(OrigemPreTriagem.FALLBACK, resultado.origem());
        assertEquals(List.of(2L), resultado.especialidades().stream()
                .map(especialidade -> especialidade.id())
                .toList());
    }

    @Test
    void flagsEmergencySymptomsAndSkipsTheIaCall() {
        Fixture fixture = fixture();
        when(fixture.preTriagemPort().salvar(any()))
                .thenAnswer(invocation -> salvoComId(invocation.getArgument(0)));

        var resultado = fixture.service().analisar(
                "Estou com dor no peito e falta de ar intensa",
                "há uma hora",
                4,
                "60 a 74 anos",
                null,
                EMAIL
        );

        assertEquals(NivelPrioridade.ALTA, resultado.nivelPrioridade());
        assertTrue(resultado.aviso().contains("atendimento de urgência"));
        verify(fixture.iaTriagemPort(), never()).sugerir(any(), any());
    }

    @Test
    void treatsInabilityToBreatheAsAnEmergencySignal() {
        Fixture fixture = fixture();
        when(fixture.preTriagemPort().salvar(any()))
                .thenAnswer(invocation -> salvoComId(invocation.getArgument(0)));

        var resultado = fixture.service().analisar(
                "Não consigo respirar",
                "agora",
                5,
                "60 a 74 anos",
                null,
                EMAIL
        );

        assertEquals(NivelPrioridade.ALTA, resultado.nivelPrioridade());
        assertTrue(resultado.aviso().contains("atendimento de urgência"));
        verify(fixture.iaTriagemPort(), never()).sugerir(any(), any());
    }

    @Test
    void doesNotTreatAnExplicitlyDeniedEmergencySymptomAsAnAlert() {
        Fixture fixture = fixture();
        when(fixture.iaTriagemPort().sugerir(any(), any()))
                .thenThrow(new PreTriagemIaIndisponivelException());
        when(fixture.preTriagemPort().salvar(any()))
                .thenAnswer(invocation -> salvoComId(invocation.getArgument(0)));

        var resultado = fixture.service().analisar(
                "Não estou com dor no peito, mas tenho tosse",
                "dois dias",
                2,
                "45 a 59 anos",
                null,
                EMAIL
        );

        assertEquals(NivelPrioridade.BAIXA, resultado.nivelPrioridade());
        assertEquals(OrigemPreTriagem.FALLBACK, resultado.origem());
        verify(fixture.iaTriagemPort()).sugerir(any(), any());
    }

    @Test
    void doesNotRecommendAnArbitrarySpecialtyWhenFallbackCannotMatchSymptoms() {
        Fixture fixture = fixture();
        when(fixture.iaTriagemPort().sugerir(any(), any()))
                .thenThrow(new PreTriagemIaIndisponivelException());
        when(fixture.preTriagemPort().salvar(any()))
                .thenAnswer(invocation -> salvoComId(invocation.getArgument(0)));

        var resultado = fixture.service().analisar(
                "Estou com um sintoma que não corresponde às especialidades do catálogo",
                "um dia",
                2,
                "45 a 59 anos",
                null,
                EMAIL
        );

        assertTrue(resultado.especialidades().isEmpty());
        assertTrue(resultado.resumo().contains(
                "Não conseguimos identificar uma especialidade adequada com segurança"
        ));
        assertEquals(OrigemPreTriagem.FALLBACK, resultado.origem());
    }

    @Test
    void catalogoVazioUsaFallbackSemInventarEspecialidades() {
        Fixture f = fixture();
        when(f.especialidadePort().listar()).thenReturn(List.of());
        when(f.preTriagemPort().salvar(any())).thenAnswer(i -> salvoComId(i.getArgument(0)));
        var resultado = f.service().analisar("Sintoma ficticio", "dois dias", 2, "60 a 74 anos", null, EMAIL);
        assertEquals(OrigemPreTriagem.FALLBACK, resultado.origem());
        assertTrue(resultado.especialidades().isEmpty());
        verify(f.iaTriagemPort(), never()).sugerir(any(), any());
        verify(f.preTriagemPort()).salvar(any());
    }

    @Test
    void catalogoVazioNaoSuprimeOrientacaoDeUrgenciaExistente() {
        Fixture f = fixture();
        when(f.especialidadePort().listar()).thenReturn(List.of());
        when(f.preTriagemPort().salvar(any())).thenAnswer(i -> salvoComId(i.getArgument(0)));
        var resultado = f.service().analisar("Dor no peito e falta de ar", "uma hora", 4, "60 a 74 anos", null, EMAIL);
        assertEquals(OrigemPreTriagem.FALLBACK, resultado.origem());
        assertEquals(NivelPrioridade.ALTA, resultado.nivelPrioridade());
        assertTrue(resultado.especialidades().isEmpty());
        assertTrue(resultado.aviso().contains("atendimento de urgência"));
        verify(f.iaTriagemPort(), never()).sugerir(any(), any());
    }

    private Fixture fixture() {
        UsuarioPort usuarioPort = mock(UsuarioPort.class);
        PacientePort pacientePort = mock(PacientePort.class);
        EspecialidadePort especialidadePort = mock(EspecialidadePort.class);
        PreTriagemPort preTriagemPort = mock(PreTriagemPort.class);
        IaTriagemPort iaTriagemPort = mock(IaTriagemPort.class);

        when(usuarioPort.buscarPorEmail(EMAIL)).thenReturn(Optional.of(
                new Usuario(
                        12L,
                        "Paciente Teste",
                        EMAIL,
                        "hash",
                        null,
                        TipoUsuario.PACIENTE,
                        true,
                        LocalDateTime.now()
                )
        ));
        when(pacientePort.buscarPorUsuario(12L)).thenReturn(Optional.of(
                new Paciente(
                        ID_PACIENTE,
                        "12345678901",
                        LocalDate.of(1960, 1, 1),
                        null,
                        null,
                        12L
                )
        ));
        when(especialidadePort.listar()).thenReturn(CATALOGO);

        return new Fixture(
                new PreTriagemService(
                        usuarioPort,
                        pacientePort,
                        especialidadePort,
                        preTriagemPort,
                        iaTriagemPort,
                        ZoneId.of("America/Recife")
                ),
                preTriagemPort,
                iaTriagemPort,
                especialidadePort
        );
    }

    private PreTriagem salvoComId(PreTriagem preTriagem) {
        assertEquals(ID_PACIENTE, preTriagem.idPaciente());
        return new PreTriagem(
                51L,
                preTriagem.idPaciente(),
                preTriagem.descricaoSintomas(),
                preTriagem.duracao(),
                preTriagem.intensidade(),
                preTriagem.faixaEtaria(),
                preTriagem.especialidadesSugeridas(),
                preTriagem.nivelPrioridade(),
                preTriagem.resumo(),
                preTriagem.origem(),
                preTriagem.idAgendamento(),
                preTriagem.criadoEm()
        );
    }

    private record Fixture(
            PreTriagemService service,
            PreTriagemPort preTriagemPort,
            IaTriagemPort iaTriagemPort,
            EspecialidadePort especialidadePort
    ) {
    }
}
