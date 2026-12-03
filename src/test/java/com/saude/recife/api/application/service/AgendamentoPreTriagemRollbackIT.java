package com.saude.recife.api.application.service;

import com.saude.recife.api.application.port.output.*;
import com.saude.recife.api.infrastructure.config.AgendamentoConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Teste opt-in, exclusivamente com fixtures sintéticas no PostgreSQL local. */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "KAN46_TEST_DB", matches = "true")
class AgendamentoPreTriagemRollbackIT {
    @Autowired AgendamentoPort agendamento;
    @Autowired DisponibilidadePort disponibilidade;
    @Autowired UsuarioPort usuario;
    @Autowired PacientePort paciente;
    @Autowired ProfissionalPort profissional;
    @Autowired PreTriagemPort triagemReal;
    @Autowired PlatformTransactionManager tm;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;
    @Autowired Environment environment;

    @Test
    void reverteAgendamentoEVinculoAposFalhaRealNaTransacao() throws SQLException {
        assertFalse(environment.matchesProfiles("prod"), "Não execute em produção.");
        try (var connection = dataSource.getConnection()) {
            String url = connection.getMetaData().getURL();
            assertTrue(url.matches("jdbc:postgresql://(localhost|127\\.0\\.0\\.1):5432/saude_recife(\\?.*)?"),
                    "Teste restrito ao banco local saude_recife.");
        }
        String email = System.getenv("KAN46_TEST_EMAIL");
        assertNotNull(email, "Informe KAN46_TEST_EMAIL de um paciente sintético.");
        Long idTriagem = Long.valueOf(System.getenv("KAN46_TEST_TRIAGEM_ID"));
        Long idDisponibilidade = Long.valueOf(System.getenv("KAN46_TEST_DISPONIBILIDADE_ID"));
        Long idPaciente = paciente.buscarPorUsuario(usuario.buscarPorEmail(email).orElseThrow().getId())
                .orElseThrow().getId();
        assertNull(triagemReal.buscarPorIdEPaciente(idTriagem, idPaciente).orElseThrow().idAgendamento(),
                "A pré-triagem de teste precisa estar sem vínculo.");
        Long antes = quantidade(idPaciente);

        PreTriagemPort triagemComFalha = mock(PreTriagemPort.class);
        when(triagemComFalha.buscarPorIdEPaciente(idTriagem, idPaciente))
                .thenAnswer(i -> triagemReal.buscarPorIdEPaciente(idTriagem, idPaciente));
        when(triagemComFalha.vincularAgendamento(eq(idTriagem), eq(idPaciente), anyLong()))
                .thenAnswer(i -> {
                    Long idAgendamento = i.getArgument(2);
                    assertTrue(triagemReal.vincularAgendamento(idTriagem, idPaciente, idAgendamento));
                    assertEquals(idAgendamento, vinculo(idTriagem));
                    assertEquals(antes + 1L, quantidade(idPaciente));
                    throw new FalhaSimulada();
                });
        var useCase = new AgendamentoConfig().agendamentoUseCase(agendamento, disponibilidade,
                usuario, paciente, profissional, triagemComFalha, tm,
                environment.getProperty("app.time-zone", "America/Recife"));
        assertThrows(FalhaSimulada.class, () -> useCase.agendar(idDisponibilidade, idTriagem, email));
        assertEquals(antes, quantidade(idPaciente));
        assertNull(vinculo(idTriagem));
    }

    private Long quantidade(Long idPaciente) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM public.agendamento WHERE id_paciente = ?", Long.class, idPaciente);
    }

    private Long vinculo(Long idTriagem) {
        return jdbc.queryForObject("SELECT id_agendamento FROM public.pre_triagem WHERE id_pre_triagem = ?", Long.class, idTriagem);
    }

    private static class FalhaSimulada extends RuntimeException { }
}
