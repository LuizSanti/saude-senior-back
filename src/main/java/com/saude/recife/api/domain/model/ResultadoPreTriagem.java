package com.saude.recife.api.domain.model;

import java.util.List;

public record ResultadoPreTriagem(
        Long id,
        List<EspecialidadeSugerida> especialidades,
        NivelPrioridade nivelPrioridade,
        String resumo,
        OrigemPreTriagem origem,
        String aviso
) {
}
