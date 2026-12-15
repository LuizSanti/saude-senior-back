package com.saude.recife.api.application.service;

import com.saude.recife.api.application.port.input.AgendamentoUseCase;
import com.saude.recife.api.application.port.output.AgendamentoPort;
import com.saude.recife.api.application.port.output.DisponibilidadePort;
import com.saude.recife.api.application.port.output.PacientePort;
import com.saude.recife.api.application.port.output.ProfissionalPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.domain.exception.*;
import com.saude.recife.api.domain.model.*;
import com.saude.recife.api.application.port.input.ResultadoAgendamento;
import com.saude.recife.api.application.port.output.PreTriagemPort;

import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

public class AgendamentoService
        implements AgendamentoUseCase {

    private final AgendamentoPort agendamentoPort;
    private final DisponibilidadePort disponibilidadePort;
    private final UsuarioPort usuarioPort;
    private final PacientePort pacientePort;
    private final ProfissionalPort profissionalPort;
    private final PreTriagemPort preTriagemPort;

    private final ZoneId zoneId;

    public AgendamentoService(
            AgendamentoPort agendamentoPort,
            DisponibilidadePort disponibilidadePort,
            UsuarioPort usuarioPort,
            PacientePort pacientePort,
            ProfissionalPort profissionalPort,
            PreTriagemPort preTriagemPort,
            ZoneId zoneId) {

        this.agendamentoPort = agendamentoPort;
        this.disponibilidadePort = disponibilidadePort;
        this.usuarioPort = usuarioPort;
        this.pacientePort = pacientePort;
        this.profissionalPort = profissionalPort;
        this.preTriagemPort = preTriagemPort;
        this.zoneId = zoneId;
    }

    @Override
    @Transactional
    public Agendamento agendar(
            Long idDisponibilidade,
            String emailUsuario) {
        return agendar(idDisponibilidade, null, emailUsuario).agendamento();
    }

    @Override
    public ResultadoAgendamento agendar(Long idDisponibilidade, Long preTriagemId,
                                         String emailUsuario) {
        Paciente paciente = obterPacienteAutenticado(emailUsuario);

        if (preTriagemId != null) {
            PreTriagem preTriagem = preTriagemPort
                    .buscarPorIdEPaciente(preTriagemId, paciente.getId())
                    .orElseThrow(() -> new PreTriagemNaoEncontradaException(preTriagemId));
            if (preTriagem.idAgendamento() != null) {
                throw new PreTriagemJaVinculadaException();
            }
        }

        Disponibilidade disponibilidade =
                disponibilidadePort
                        .buscarPorIdComBloqueio(idDisponibilidade)
                        .orElseThrow(
                                () ->
                                        new DisponibilidadeNaoEncontradaException(
                                                idDisponibilidade
                                        )
                        );

        if (!disponibilidade.isAtivo()
                || !disponibilidadePort.possuiAssociacoesValidas(idDisponibilidade)) {
            throw new HorarioIndisponivelException();
        }

        OffsetDateTime inicio = disponibilidade.getData()
                .atTime(disponibilidade.getHoraInicio()).atZone(zoneId).toOffsetDateTime();
        OffsetDateTime fim = disponibilidade.getData()
                .atTime(disponibilidade.getHoraFim()).atZone(zoneId).toOffsetDateTime();

        if (!inicio.isAfter(OffsetDateTime.now(zoneId))) {
            throw new HorarioIndisponivelException();
        }
        if (agendamentoPort.existeConflitoProfissional(disponibilidade.getIdProfissional(), inicio, fim)) {
            throw new HorarioIndisponivelException();
        }

        Agendamento agendamento = new Agendamento(
                null, paciente.getId(), disponibilidade.getIdProfissional(),
                disponibilidade.getIdClinica(), disponibilidade.getIdEspecialidade(), null,
                inicio, fim, StatusAgendamento.CONFIRMADO, gerarCodigoConfirmacao(),
                OffsetDateTime.now(zoneId), null, null, disponibilidade.isDemonstrativo()
        );
        Agendamento salvo = agendamentoPort.salvar(agendamento);

        // A atualização condicional protege contra duas requisições simultâneas.
        // A exceção faz o TransactionTemplate reverter a criação do agendamento.
        if (preTriagemId != null && !preTriagemPort.vincularAgendamento(
                preTriagemId, paciente.getId(), salvo.getId())) {
            throw new PreTriagemJaVinculadaException();
        }
        return new ResultadoAgendamento(salvo, preTriagemId);
    }

    @Override
    public Agendamento cancelar(
            Long idAgendamento,
            String emailUsuario) {

        Paciente paciente =
                obterPacienteAutenticado(emailUsuario);

        Agendamento agendamento =
                agendamentoPort
                        .buscarPorIdEPaciente(
                                idAgendamento,
                                paciente.getId()
                        )
                        .orElseThrow(
                                () ->
                                        new AgendamentoNaoEncontradoException(
                                                idAgendamento
                                        )
                        );

        agendamento.cancelar(
                OffsetDateTime.now(zoneId)
        );

        return agendamentoPort.salvar(
                agendamento
        );
    }

    @Override
    public List<Agendamento> listarMeus(
            String emailUsuario,
            boolean demonstrativo) {

        Paciente paciente =
                obterPacienteAutenticado(emailUsuario);

        return agendamentoPort
                .listarPorPaciente(
                        paciente.getId(),
                        demonstrativo
                );
    }

    @Override
    public List<Agendamento> listarAgendaProfissional(String emailUsuario) {
        Profissional profissional = obterProfissionalAutenticado(emailUsuario);
        return agendamentoPort.listarPorProfissional(profissional.getId());
    }

    @Override
    public Agendamento alterarStatusPorProfissional(
            Long idAgendamento,
            StatusAgendamento status,
            String motivoCancelamento,
            String emailUsuario) {

        Profissional profissional = obterProfissionalAutenticado(emailUsuario);
        Agendamento agendamento = agendamentoPort
                .buscarPorIdEProfissional(idAgendamento, profissional.getId())
                .orElseThrow(() -> new AgendamentoNaoEncontradoException(idAgendamento));

        OffsetDateTime agora = OffsetDateTime.now(zoneId);
        if (status == StatusAgendamento.CANCELADO) {
            agendamento.cancelarPorProfissional(agora, motivoCancelamento);
        } else if (status == StatusAgendamento.REALIZADO) {
            agendamento.marcarRealizado(agora);
        } else {
            throw new AgendamentoTransicaoInvalidaException(
                    "O profissional só pode desmarcar ou concluir uma consulta."
            );
        }

        return agendamentoPort.salvar(agendamento);
    }

    private Paciente obterPacienteAutenticado(
            String emailUsuario) {

        Usuario usuario =
                usuarioPort
                        .buscarPorEmail(emailUsuario)
                        .orElseThrow(
                                () ->
                                        new UsuarioNaoEncontradoException(
                                                emailUsuario
                                        )
                        );

        if (!usuario.isAtivo()) {
            throw new UsuarioInativoException();
        }

        if (usuario.getTipoUsuario()
                != TipoUsuario.PACIENTE) {

            throw new UsuarioNaoEhPacienteException(
                    usuario.getId()
            );
        }

        return pacientePort
                .buscarPorUsuario(usuario.getId())
                .orElseThrow(
                        () -> new PacienteNaoEncontradoParaUsuarioException(
                                usuario.getId()
                        )
                );
    }

    private Profissional obterProfissionalAutenticado(String emailUsuario) {
        Usuario usuario = usuarioPort
            .buscarPorEmail(emailUsuario)
            .orElseThrow(() -> new UsuarioNaoEncontradoException(emailUsuario));

        if (!usuario.isAtivo()) {
            throw new UsuarioInativoException();
        }

        if (usuario.getTipoUsuario() != TipoUsuario.PROFISSIONAL) {
            throw new UsuarioNaoEhProfissionalException(usuario.getId());
        }

        return profissionalPort
            .buscarPorUsuario(usuario.getId())
            .filter(Profissional::isAtivo)
            .orElseThrow(
                    () -> new ProfissionalNaoEncontradoParaUsuarioException(
                            usuario.getId()
                    )
            );
    }

    private String gerarCodigoConfirmacao() {

        return UUID
                .randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12)
                .toUpperCase();
    }

    @Override
    public List<ResultadoAgendamento> listarMeusComPreTriagem(
            String emailUsuario,
            boolean demonstrativo) {
        return listarMeus(emailUsuario, demonstrativo).stream()
                .map(agendamento -> new ResultadoAgendamento(agendamento,
                        preTriagemPort.buscarIdPorAgendamentoEPaciente(
                                agendamento.getId(), agendamento.getIdPaciente()).orElse(null)))
                .toList();
    }
}
