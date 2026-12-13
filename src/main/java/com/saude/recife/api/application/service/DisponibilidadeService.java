package com.saude.recife.api.application.service;

import com.saude.recife.api.application.port.input.DisponibilidadeUseCase;
import com.saude.recife.api.application.port.output.AgendamentoPort;
import com.saude.recife.api.application.port.output.ClinicaPort;
import com.saude.recife.api.application.port.output.DisponibilidadePort;
import com.saude.recife.api.application.port.output.EspecialidadePort;
import com.saude.recife.api.application.port.output.ProfissionalPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.domain.exception.AcessoDisponibilidadeNegadoException;
import com.saude.recife.api.domain.exception.ConflitoDisponibilidadeException;
import com.saude.recife.api.domain.exception.DisponibilidadeInvalidaException;
import com.saude.recife.api.domain.exception.DisponibilidadeNaoEncontradaException;
import com.saude.recife.api.domain.exception.ProfissionalNaoEncontradoParaUsuarioException;
import com.saude.recife.api.domain.exception.UsuarioInativoException;
import com.saude.recife.api.domain.exception.UsuarioNaoEncontradoException;
import com.saude.recife.api.domain.model.Disponibilidade;
import com.saude.recife.api.domain.model.Profissional;
import com.saude.recife.api.domain.model.TipoUsuario;
import com.saude.recife.api.domain.model.Usuario;
import com.saude.recife.api.domain.model.DisponibilidadeConsulta;

import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class DisponibilidadeService
        implements DisponibilidadeUseCase {

    private static final long DURACAO_CONSULTA_MINUTOS = 30;

    private final DisponibilidadePort disponibilidadePort;
    private final AgendamentoPort agendamentoPort;
    private final ProfissionalPort profissionalPort;
    private final UsuarioPort usuarioPort;
    private final ClinicaPort clinicaPort;
    private final EspecialidadePort especialidadePort;
    private final ZoneId zoneId;

    public DisponibilidadeService(
            DisponibilidadePort disponibilidadePort,
            AgendamentoPort agendamentoPort,
            ProfissionalPort profissionalPort,
            UsuarioPort usuarioPort,
            ClinicaPort clinicaPort,
            EspecialidadePort especialidadePort,
            ZoneId zoneId) {

        this.disponibilidadePort = disponibilidadePort;
        this.agendamentoPort = agendamentoPort;
        this.profissionalPort = profissionalPort;
        this.usuarioPort = usuarioPort;
        this.clinicaPort = clinicaPort;
        this.especialidadePort = especialidadePort;
        this.zoneId = zoneId;
    }

    @Override
    public List<DisponibilidadeConsulta> consultar(
            LocalDate data,
            Long clinicaId,
            Long especialidadeId,
            Long profissionalId,
            boolean demonstrativo) {

        return disponibilidadePort.consultar(
                data,
                clinicaId,
                especialidadeId,
                profissionalId,
                demonstrativo
        );
    }

    @Override
    public List<Disponibilidade> listarDoProfissional(String emailUsuario) {
        Profissional profissional = obterProfissional(emailUsuario);
        return disponibilidadePort.listarPorProfissional(profissional.getId());
    }

    @Override
    @Transactional
    public List<Disponibilidade> criarParaProfissional(Long clinicaId,
            Long especialidadeId, LocalDate data, LocalTime horaInicio,
            LocalTime horaFim, String emailUsuario) {
        return cadastrar(null, clinicaId, especialidadeId, data, horaInicio,
                horaFim, emailUsuario);
    }

    @Override
    @Transactional
    public List<Disponibilidade> cadastrar(Long profissionalId, Long clinicaId,
            Long especialidadeId, LocalDate data, LocalTime horaInicio,
            LocalTime horaFim, String emailUsuario) {
        Profissional profissional = resolverProfissional(profissionalId, emailUsuario);
        validarPeriodo(data, horaInicio, horaFim);
        validarVinculos(profissional.getId(), clinicaId, especialidadeId);

        if (disponibilidadePort.existeSobreposicao(profissional.getId(), data, horaInicio, horaFim)
                || agendamentoPort.existeConflitoProfissional(profissional.getId(),
                data.atTime(horaInicio).atZone(zoneId).toOffsetDateTime(),
                data.atTime(horaFim).atZone(zoneId).toOffsetDateTime())) {
            throw new ConflitoDisponibilidadeException(
                    "O período informado conflita com outro horário ou agendamento.");
        }

        List<Disponibilidade> horarios = new ArrayList<>();
        for (LocalTime inicio = horaInicio; inicio.isBefore(horaFim);
                inicio = inicio.plusMinutes(DURACAO_CONSULTA_MINUTOS)) {
            horarios.add(new Disponibilidade(null, profissional.getId(), clinicaId,
                    especialidadeId, data, inicio, inicio.plusMinutes(DURACAO_CONSULTA_MINUTOS),
                    true, profissional.isDemonstrativo()));
        }
        return disponibilidadePort.salvarTodas(horarios);
    }

    private void validarPeriodo(LocalDate data, LocalTime inicio, LocalTime fim) {
        if (data == null || inicio == null || fim == null || !fim.isAfter(inicio)) {
            throw new DisponibilidadeInvalidaException("Informe uma data e um período válido.");
        }
        if (inicio.getSecond() != 0 || inicio.getNano() != 0
                || fim.getSecond() != 0 || fim.getNano() != 0
                || Duration.between(inicio, fim).toMinutes() % DURACAO_CONSULTA_MINUTOS != 0) {
            throw new DisponibilidadeInvalidaException(
                    "Informe horários com precisão de minutos e duração múltipla de 30 minutos.");
        }
        if (!data.atTime(inicio).atZone(zoneId).isAfter(ZonedDateTime.now(zoneId))) {
            throw new DisponibilidadeInvalidaException("O horário deve estar no futuro.");
        }
    }

    private void validarVinculos(Long profissionalId, Long clinicaId, Long especialidadeId) {
        if (clinicaId == null || clinicaId <= 0 || clinicaPort.buscarPorId(clinicaId)
                .filter(clinica -> clinica.isAtivo()).isEmpty()) {
            throw new DisponibilidadeInvalidaException("Clínica inexistente ou inativa.");
        }
        if (especialidadeId == null || especialidadeId <= 0 || especialidadePort.buscarPorId(especialidadeId)
                .filter(especialidade -> especialidade.isAtivo()).isEmpty()) {
            throw new DisponibilidadeInvalidaException("Especialidade inexistente ou inativa.");
        }
        if (!profissionalPort.estaVinculadoAClinica(profissionalId, clinicaId)
                || !profissionalPort.possuiEspecialidade(profissionalId, especialidadeId)
                || !clinicaPort.ofereceEspecialidade(clinicaId, especialidadeId)) {
            throw new DisponibilidadeInvalidaException(
                    "O profissional, a clínica e a especialidade precisam estar vinculados antes de cadastrar horários.");
        }
    }

    private Profissional resolverProfissional(Long profissionalId, String emailUsuario) {
        Usuario usuario = obterUsuarioAtivo(emailUsuario);
        if (usuario.getTipoUsuario() == TipoUsuario.ADMIN) {
            if (profissionalId == null || profissionalId <= 0) {
                throw new DisponibilidadeInvalidaException("Informe um profissional válido.");
            }
            Profissional profissional = profissionalPort.buscarPorId(profissionalId)
                    .filter(Profissional::isAtivo)
                    .orElseThrow(() -> new DisponibilidadeInvalidaException("Profissional inexistente ou inativo."));
            if (usuarioPort.buscarPorId(profissional.getIdUsuario()).filter(Usuario::isAtivo)
                    .filter(conta -> conta.getTipoUsuario() == TipoUsuario.PROFISSIONAL).isEmpty()) {
                throw new DisponibilidadeInvalidaException("A conta do profissional não está habilitada.");
            }
            return profissional;
        }
        Profissional profissional = obterProfissionalDoUsuario(usuario);
        if (profissionalId != null && !profissionalId.equals(profissional.getId())) {
            throw new AcessoDisponibilidadeNegadoException();
        }
        return profissional;
    }

    @Override
    @Transactional
    public void inativarDoProfissional(Long id, String emailUsuario) {
        inativar(id, emailUsuario);
    }

    @Override
    @Transactional
    public void inativar(Long id, String emailUsuario) {
        Usuario usuario = obterUsuarioAtivo(emailUsuario);
        if (usuario.getTipoUsuario() != TipoUsuario.ADMIN
                && usuario.getTipoUsuario() != TipoUsuario.PROFISSIONAL) {
            throw new AcessoDisponibilidadeNegadoException();
        }
        Disponibilidade existente = disponibilidadePort.buscarPorIdComBloqueio(id)
                .orElseThrow(() -> new DisponibilidadeNaoEncontradaException(id));
        if (usuario.getTipoUsuario() == TipoUsuario.PROFISSIONAL
                && !obterProfissionalDoUsuario(usuario).getId().equals(existente.getIdProfissional())) {
            throw new AcessoDisponibilidadeNegadoException();
        }
        if (!existente.isAtivo()) {
            return;
        }
        if (agendamentoPort.existeAgendamentoNoPeriodo(existente.getIdProfissional(),
                existente.getData().atTime(existente.getHoraInicio()).atZone(zoneId).toOffsetDateTime(),
                existente.getData().atTime(existente.getHoraFim()).atZone(zoneId).toOffsetDateTime())) {
            throw new ConflitoDisponibilidadeException(
                    "Não é possível inativar um horário associado a um agendamento.");
        }
        disponibilidadePort.salvar(new Disponibilidade(existente.getId(), existente.getIdProfissional(),
                existente.getIdClinica(), existente.getIdEspecialidade(), existente.getData(),
                existente.getHoraInicio(), existente.getHoraFim(), false, existente.isDemonstrativo()));
    }

    private Usuario obterUsuarioAtivo(String emailUsuario) {
        Usuario usuario = usuarioPort.buscarPorEmail(emailUsuario)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(emailUsuario));
        if (!usuario.isAtivo()) {
            throw new UsuarioInativoException();
        }
        return usuario;
    }

    private Profissional obterProfissionalDoUsuario(Usuario usuario) {
        if (usuario.getTipoUsuario() != TipoUsuario.PROFISSIONAL) {
            throw new AcessoDisponibilidadeNegadoException();
        }
        return profissionalPort.buscarPorUsuario(usuario.getId()).filter(Profissional::isAtivo)
                .orElseThrow(() -> new ProfissionalNaoEncontradoParaUsuarioException(usuario.getId()));
    }

    private Profissional obterProfissional(String emailUsuario) {
        return obterProfissionalDoUsuario(obterUsuarioAtivo(emailUsuario));
    }
}
