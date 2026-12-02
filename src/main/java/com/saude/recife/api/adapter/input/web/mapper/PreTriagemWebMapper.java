package com.saude.recife.api.adapter.input.web.mapper;

import com.saude.recife.api.adapter.input.web.dto.response.EspecialidadeSugeridaResponse;
import com.saude.recife.api.adapter.input.web.dto.response.PreTriagemResponse;
import com.saude.recife.api.domain.model.ResultadoPreTriagem;
import org.springframework.stereotype.Component;

@Component
public class PreTriagemWebMapper {

    public PreTriagemResponse paraResponse(ResultadoPreTriagem resultado) {
        return new PreTriagemResponse(
                resultado.id(),
                resultado.especialidades().stream()
                        .map(especialidade -> new EspecialidadeSugeridaResponse(
                                especialidade.id(),
                                especialidade.nome()
                        ))
                        .toList(),
                resultado.nivelPrioridade(),
                resultado.resumo(),
                resultado.origem(),
                resultado.aviso()
        );
    }
}
