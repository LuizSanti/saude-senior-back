package com.saude.recife.api.adapter.output.persistence.adapter;

import com.saude.recife.api.adapter.output.persistence.mapper.PreTriagemPersistenceMapper;
import com.saude.recife.api.adapter.output.persistence.repository.PreTriagemRepository;
import com.saude.recife.api.application.port.output.PreTriagemPort;
import com.saude.recife.api.domain.model.PreTriagem;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class PreTriagemPersistenceAdapter implements PreTriagemPort {
    private final PreTriagemRepository repository;
    private final PreTriagemPersistenceMapper mapper;

    public PreTriagemPersistenceAdapter(PreTriagemRepository repository,
                                        PreTriagemPersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public PreTriagem salvar(PreTriagem preTriagem) {
        return mapper.paraDomain(repository.save(mapper.paraEntity(preTriagem)));
    }

    @Override
    public Optional<PreTriagem> buscarPorIdEPaciente(Long idPreTriagem, Long idPaciente) {
        return repository.findByIdAndIdPaciente(idPreTriagem, idPaciente)
                .map(mapper::paraDomain);
    }

    @Override
    public boolean vincularAgendamento(Long idPreTriagem, Long idPaciente, Long idAgendamento) {
        return repository.vincularAgendamento(idPreTriagem, idPaciente, idAgendamento) == 1;
    }

    @Override
    public Optional<Long> buscarIdPorAgendamentoEPaciente(Long idAgendamento, Long idPaciente) {
        return repository.buscarIdPorAgendamentoEPaciente(idAgendamento, idPaciente);
    }
}
