package com.saude.recife.api.adapter.output.persistence.adapter;

import com.saude.recife.api.adapter.output.persistence.entity.ProfissionalEntity;
import com.saude.recife.api.adapter.output.persistence.mapper.ProfissionalPersistenceMapper;
import com.saude.recife.api.adapter.output.persistence.repository.ProfissionalRepository;
import com.saude.recife.api.application.port.output.ProfissionalPort;
import com.saude.recife.api.domain.model.Profissional;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;

import com.saude.recife.api.domain.model.ProfissionalBusca;
import com.saude.recife.api.adapter.output.persistence.projection.ProfissionalBuscaProjection;

import java.util.List;
import java.util.Optional;

@Component
public class ProfissionalPersistenceAdapter
        implements ProfissionalPort {

    private final ProfissionalRepository repository;
    private final ProfissionalPersistenceMapper mapper;

    public ProfissionalPersistenceAdapter(
            ProfissionalRepository repository,
            ProfissionalPersistenceMapper mapper) {

        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Profissional salvar(
            Profissional profissional) {

        ProfissionalEntity entity =
                mapper.paraEntity(profissional);

        ProfissionalEntity salvo =
                repository.save(entity);

        return mapper.paraDomain(salvo);
    }

    @Override
    public Optional<Profissional> buscarPorId(Long id) {

        return repository.findById(id)
                .map(mapper::paraDomain);
    }

    @Override
    public Optional<Profissional> buscarPorUsuario(Long idUsuario) {
        return repository.findByIdUsuario(idUsuario)
                .map(mapper::paraDomain);
    }

    @Override
    public List<Profissional> listar() {

        return repository.findAll()
                .stream()
                .map(mapper::paraDomain)
                .toList();
    }

    @Override
    public List<Profissional> listar(boolean demonstrativo) {
        return repository.findAllByDemonstrativo(demonstrativo)
                .stream()
                .map(mapper::paraDomain)
                .toList();
    }

    @Override
    public boolean existePorCpf(String cpf) {
        return repository.existsByCpf(cpf);
    }

    @Override
    public boolean existePorUsuario(Long idUsuario) {
        return repository.existsByIdUsuario(idUsuario);
    }

    @Override
    public boolean existePorRegistro(
            String registroProfissional,
            String conselho,
            String ufRegistro) {

        return repository
                .existsByRegistroProfissionalAndConselhoAndUfRegistro(
                        registroProfissional,
                        conselho,
                        ufRegistro
                );
    }

    @Override
    public boolean estaVinculadoAClinica(Long idProfissional, Long idClinica) {
        return repository.estaVinculadoAClinica(idProfissional, idClinica);
    }

    @Override
    public boolean possuiEspecialidade(Long idProfissional, Long idEspecialidade) {
        return repository.possuiEspecialidade(idProfissional, idEspecialidade);
    }

    @Override
    public List<ProfissionalBusca> buscar(
            Long clinicaId,
            Long especialidadeId) {

        var grupos = new LinkedHashMap<
                Long,
                List<ProfissionalBuscaProjection>
                >();

        for (var linha : repository.buscarCatalogo(
                clinicaId,
                especialidadeId)) {

            grupos.computeIfAbsent(
                    linha.getId(),
                    id -> new ArrayList<>()
            ).add(linha);
        }

        return grupos.values()
                .stream()
                .map(linhas -> {

                    var primeiro = linhas.get(0);

                    var clinicas = new LinkedHashMap<
                            Long, ProfissionalBusca.Vinculo>();

                    var especialidades = new LinkedHashMap<
                            Long, ProfissionalBusca.Vinculo>();

                    for (var linha : linhas) {

                        if (linha.getClinicaId() != null) {

                            clinicas.putIfAbsent(
                                    linha.getClinicaId(),
                                    new ProfissionalBusca.Vinculo(
                                            linha.getClinicaId(),
                                            linha.getClinicaNome()
                                    )
                            );
                        }

                        if (linha.getEspecialidadeId() != null) {

                            especialidades.putIfAbsent(
                                    linha.getEspecialidadeId(),
                                    new ProfissionalBusca.Vinculo(
                                            linha.getEspecialidadeId(),
                                            linha.getEspecialidadeNome()
                                    )
                            );
                        }
                    }

                    return new ProfissionalBusca(
                            primeiro.getId(),
                            primeiro.getNome(),
                            primeiro.getConselho(),
                            primeiro.getRegistroProfissional(),
                            primeiro.getUfRegistro(),
                            List.copyOf(clinicas.values()),
                            List.copyOf(especialidades.values())
                    );

                }).toList();
    }
}