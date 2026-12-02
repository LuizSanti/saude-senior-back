package com.saude.recife.api.adapter.output.persistence.mapper;

import com.saude.recife.api.adapter.output.persistence.entity.PreTriagemEntity;
import com.saude.recife.api.domain.model.PreTriagem;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class PreTriagemPersistenceMapper {

    public PreTriagemEntity paraEntity(PreTriagem preTriagem) {
        return new PreTriagemEntity(
                preTriagem.id(),
                preTriagem.idPaciente(),
                preTriagem.descricaoSintomas(),
                preTriagem.duracao(),
                (short) preTriagem.intensidade(),
                preTriagem.faixaEtaria(),
                preTriagem.especialidadesSugeridas().stream()
                        .map(String::valueOf)
                        .collect(Collectors.joining(",")),
                preTriagem.nivelPrioridade(),
                preTriagem.resumo(),
                preTriagem.origem(),
                preTriagem.idAgendamento(),
                preTriagem.criadoEm()
        );
    }

    public PreTriagem paraDomain(PreTriagemEntity entity) {
        String especialidadesSalvas = entity.getEspecialidadesSugeridas();
        List<Long> especialidades = especialidadesSalvas == null
                || especialidadesSalvas.isBlank()
                ? List.of()
                : Arrays.stream(especialidadesSalvas.split(","))
                        .map(String::trim)
                        .map(Long::valueOf)
                        .toList();
        return new PreTriagem(
                entity.getId(),
                entity.getIdPaciente(),
                entity.getDescricaoSintomas(),
                entity.getDuracao(),
                entity.getIntensidade(),
                entity.getFaixaEtaria(),
                especialidades,
                entity.getNivelPrioridade(),
                entity.getResumo(),
                entity.getOrigem(),
                entity.getIdAgendamento(),
                entity.getCriadoEm()
        );
    }
}
