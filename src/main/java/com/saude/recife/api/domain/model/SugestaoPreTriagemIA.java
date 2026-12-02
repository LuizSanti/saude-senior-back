package com.saude.recife.api.domain.model;

import java.util.List;

public record SugestaoPreTriagemIA(
        List<Long> especialidadesIds,
        NivelPrioridade nivelPrioridade,
        String resumo
) {
}
