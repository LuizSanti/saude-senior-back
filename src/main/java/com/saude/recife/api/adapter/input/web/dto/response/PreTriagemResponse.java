package com.saude.recife.api.adapter.input.web.dto.response;

import com.saude.recife.api.domain.model.NivelPrioridade;
import com.saude.recife.api.domain.model.OrigemPreTriagem;

import java.util.List;

public record PreTriagemResponse(
        Long idPreTriagem,
        List<EspecialidadeSugeridaResponse> especialidades,
        NivelPrioridade nivelPrioridade,
        String resumo,
        OrigemPreTriagem origem,
        String aviso
) {
}
