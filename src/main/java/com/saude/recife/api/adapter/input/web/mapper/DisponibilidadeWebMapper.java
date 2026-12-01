package com.saude.recife.api.adapter.input.web.mapper;

import com.saude.recife.api.adapter.input.web.dto.response.DisponibilidadeResponse;
import com.saude.recife.api.domain.model.Disponibilidade;
import org.springframework.stereotype.Component;
import com.saude.recife.api.adapter.input.web.dto.response.DisponibilidadeConsultaResponse;
import com.saude.recife.api.domain.model.DisponibilidadeConsulta;

@Component
public class DisponibilidadeWebMapper {

    public DisponibilidadeResponse paraResponse(
            Disponibilidade disponibilidade) {

        return new DisponibilidadeResponse(
                disponibilidade.getId(),
                disponibilidade.getIdProfissional(),
                disponibilidade.getIdClinica(),
                disponibilidade.getIdEspecialidade(),
                disponibilidade.getData(),
                disponibilidade.getHoraInicio(),
                disponibilidade.getHoraFim(),
                disponibilidade.isAtivo(),
                disponibilidade.isDemonstrativo()
        );
    }

    public DisponibilidadeConsultaResponse paraConsultaResponse(
            DisponibilidadeConsulta disponibilidade) {

        return new DisponibilidadeConsultaResponse(
                disponibilidade.id(),
                disponibilidade.data(),
                disponibilidade.horaInicio(),
                disponibilidade.horaFim(),
                disponibilidade.clinicaId(),
                disponibilidade.clinicaNome(),
                disponibilidade.profissionalId(),
                disponibilidade.profissionalNome(),
                disponibilidade.especialidadeId(),
                disponibilidade.especialidadeNome(),
                disponibilidade.demonstrativo()
        );
    }
}