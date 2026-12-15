package com.saude.recife.api.infrastructure.config;

import com.saude.recife.api.application.port.input.AgendamentoUseCase;
import com.saude.recife.api.application.port.input.ResultadoAgendamento;
import com.saude.recife.api.application.port.output.AgendamentoPort;
import com.saude.recife.api.application.port.output.DisponibilidadePort;
import com.saude.recife.api.application.port.output.PacientePort;
import com.saude.recife.api.application.port.output.PreTriagemPort;
import com.saude.recife.api.application.port.output.ProfissionalPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.application.service.AgendamentoService;
import com.saude.recife.api.domain.model.Agendamento;
import com.saude.recife.api.domain.model.StatusAgendamento;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.ZoneId;
import java.util.List;

@Configuration
public class AgendamentoConfig {

    @Bean
    public AgendamentoUseCase agendamentoUseCase(

            AgendamentoPort agendamentoPort,

            DisponibilidadePort disponibilidadePort,

            UsuarioPort usuarioPort,

            PacientePort pacientePort,

            ProfissionalPort profissionalPort,

            PreTriagemPort preTriagemPort,

            PlatformTransactionManager transactionManager,

            @Value(
                    "${app.time-zone:America/Recife}"
            )
            String timeZone) {

        AgendamentoUseCase real =
                new AgendamentoService(
                        agendamentoPort,
                        disponibilidadePort,
                        usuarioPort,
                        pacientePort,
                        profissionalPort,
                        preTriagemPort,
                        ZoneId.of(timeZone)
                );

        TransactionTemplate tx =
                new TransactionTemplate(
                        transactionManager
                );

        return new AgendamentoUseCase() {

            @Override
            public Agendamento agendar(
                    Long idDisponibilidade,
                    String emailUsuario) {

                return tx.execute(
                        status ->
                                real.agendar(
                                        idDisponibilidade,
                                        emailUsuario
                                )
                );
            }

            @Override
            public ResultadoAgendamento agendar(
                    Long idDisponibilidade,
                    Long preTriagemId,
                    String emailUsuario) {

                return tx.execute(
                        status ->
                                real.agendar(
                                        idDisponibilidade,
                                        preTriagemId,
                                        emailUsuario
                                )
                );
            }

            @Override
            public Agendamento cancelar(
                    Long idAgendamento,
                    String emailUsuario) {

                return real.cancelar(
                        idAgendamento,
                        emailUsuario
                );
            }

            @Override
            public List<Agendamento> listarMeus(
                    String emailUsuario,
                    boolean demonstrativo) {

                return real.listarMeus(
                        emailUsuario,
                        demonstrativo
                );
            }

            @Override
            public List<ResultadoAgendamento>
            listarMeusComPreTriagem(
                    String emailUsuario,
                    boolean demonstrativo) {

                return real.listarMeusComPreTriagem(
                        emailUsuario,
                        demonstrativo
                );
            }

            @Override
            public List<Agendamento>
            listarAgendaProfissional(
                    String emailUsuario) {

                return real.listarAgendaProfissional(
                        emailUsuario
                );
            }

            @Override
            public Agendamento alterarStatusPorProfissional(
                    Long idAgendamento,
                    StatusAgendamento status,
                    String motivoCancelamento,
                    String emailUsuario) {

                return real.alterarStatusPorProfissional(
                        idAgendamento,
                        status,
                        motivoCancelamento,
                        emailUsuario
                );
            }
        };
    }
}