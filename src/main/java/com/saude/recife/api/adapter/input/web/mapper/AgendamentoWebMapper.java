package com.saude.recife.api.adapter.input.web.mapper;

import com.saude.recife.api.adapter.input.web.dto.response.AgendamentoResponse;
import com.saude.recife.api.application.port.input.ResultadoAgendamento;
import com.saude.recife.api.domain.model.Agendamento;
import org.springframework.stereotype.Component;

@Component
public class AgendamentoWebMapper {

    public AgendamentoResponse paraResponse(
            Agendamento agendamento) {

        return paraResponse(
                agendamento,
                null
        );
    }

    public AgendamentoResponse paraResponse(
            ResultadoAgendamento resultado) {

        return paraResponse(
                resultado.agendamento(),
                resultado.preTriagemId()
        );
    }

    private AgendamentoResponse paraResponse(
            Agendamento agendamento,
            Long preTriagemId) {

        return new AgendamentoResponse(
                agendamento.getId(),
                preTriagemId,
                agendamento.getCodigoConfirmacao(),
                agendamento.getStatus().name(),
                agendamento.getIdProfissional(),
                agendamento.getIdClinica(),
                agendamento.getIdEspecialidade(),
                agendamento.getInicio(),
                agendamento.getFim(),
                agendamento.getCriadoEm(),
                agendamento.getCanceladoEm(),
                agendamento.isDemonstrativo()
        );
    }
}