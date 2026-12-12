package com.saude.recife.api.adapter.output.persistence.adapter;

import com.saude.recife.api.adapter.output.persistence.entity.AgendamentoEntity;
import com.saude.recife.api.adapter.output.persistence.mapper.AgendamentoPersistenceMapper;
import com.saude.recife.api.adapter.output.persistence.repository.AgendamentoRepository;
import com.saude.recife.api.application.port.output.AgendamentoPort;
import com.saude.recife.api.domain.model.Agendamento;
import com.saude.recife.api.domain.model.StatusAgendamento;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.saude.recife.api.domain.exception.AgendamentoNaoEncontradoException;
import com.saude.recife.api.domain.exception.AgendamentoTransicaoInvalidaException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Component
public class AgendamentoPersistenceAdapter
        implements AgendamentoPort {

    private final AgendamentoRepository repository;
    private final AgendamentoPersistenceMapper mapper;

    public AgendamentoPersistenceAdapter(
            AgendamentoRepository repository,
            AgendamentoPersistenceMapper mapper) {

        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public Agendamento salvar(
            Agendamento agendamento) {

        if (agendamento.getId() != null &&
                (agendamento.getStatus() == StatusAgendamento.CANCELADO
                        || agendamento.getStatus() == StatusAgendamento.REALIZADO)) {
            int alterados = repository.alterarStatusSeAtual(
                    agendamento.getId(), StatusAgendamento.CONFIRMADO,
                    agendamento.getStatus(), agendamento.getCanceladoEm(),
                    agendamento.getMotivoCancelamento());
            AgendamentoEntity atual = repository.findById(agendamento.getId())
                    .orElseThrow(() -> new AgendamentoNaoEncontradoException(agendamento.getId()));
            if (alterados == 0 && !(agendamento.getStatus() == StatusAgendamento.CANCELADO
                    && atual.getStatus() == StatusAgendamento.CANCELADO)) {
                throw new AgendamentoTransicaoInvalidaException(
                        "O status da consulta foi alterado. Atualize a lista e tente novamente.");
            }
            return mapper.paraDomain(atual);
        }

        AgendamentoEntity entity =
                mapper.paraEntity(agendamento);

        AgendamentoEntity salvo =
                repository.saveAndFlush(entity);

        return mapper.paraDomain(salvo);
    }

    @Override
    public Optional<Agendamento> buscarPorIdEPaciente(
            Long idAgendamento,
            Long idPaciente) {

        return repository
                .findByIdAndIdPaciente(
                        idAgendamento,
                        idPaciente
                )
                .map(mapper::paraDomain);
    }

    @Override
    public List<Agendamento> listarPorPaciente(
            Long idPaciente) {

        return repository
                .findByIdPacienteAndDemonstrativoFalseOrderByInicioDesc(
                        idPaciente
                )
                .stream()
                .map(mapper::paraDomain)
                .toList();
    }

    @Override
    public Optional<Agendamento> buscarPorIdEProfissional(
            Long idAgendamento,
            Long idProfissional) {

        return repository
                .findByIdAndIdProfissional(idAgendamento, idProfissional)
                .map(mapper::paraDomain);
    }

    @Override
    public List<Agendamento> listarPorProfissional(Long idProfissional) {
        return repository
                .findByIdProfissionalAndDemonstrativoFalseOrderByInicioAsc(idProfissional)
                .stream()
                .map(mapper::paraDomain)
                .toList();
    }

    @Override
    public boolean existeConflitoProfissional(
            Long idProfissional,
            OffsetDateTime inicio,
            OffsetDateTime fim) {

        return repository
                .contarConflitosProfissional(
                        idProfissional,
                        inicio,
                        fim,
                        StatusAgendamento.CONFIRMADO
                ) > 0;
    }
}