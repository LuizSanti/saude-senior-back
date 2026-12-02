package com.saude.recife.api.domain.model;

import java.time.OffsetDateTime;
import java.util.List;

public record PreTriagem(
        Long id,
        Long idPaciente,
        String descricaoSintomas,
        String duracao,
        int intensidade,
        String faixaEtaria,
        List<Long> especialidadesSugeridas,
        NivelPrioridade nivelPrioridade,
        String resumo,
        OrigemPreTriagem origem,
        Long idAgendamento,
        OffsetDateTime criadoEm
) {
}
