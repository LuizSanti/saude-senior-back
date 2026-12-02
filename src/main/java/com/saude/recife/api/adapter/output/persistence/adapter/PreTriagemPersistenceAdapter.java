package com.saude.recife.api.adapter.output.persistence.adapter;

import com.saude.recife.api.adapter.output.persistence.mapper.PreTriagemPersistenceMapper;
import com.saude.recife.api.adapter.output.persistence.repository.PreTriagemRepository;
import com.saude.recife.api.application.port.output.PreTriagemPort;
import com.saude.recife.api.domain.model.PreTriagem;
import org.springframework.stereotype.Component;

@Component
public class PreTriagemPersistenceAdapter implements PreTriagemPort {

    private final PreTriagemRepository repository;
    private final PreTriagemPersistenceMapper mapper;

    public PreTriagemPersistenceAdapter(
            PreTriagemRepository repository,
            PreTriagemPersistenceMapper mapper
    ) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public PreTriagem salvar(PreTriagem preTriagem) {
        return mapper.paraDomain(
                repository.save(mapper.paraEntity(preTriagem))
        );
    }
}
