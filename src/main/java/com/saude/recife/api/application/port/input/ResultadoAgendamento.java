package com.saude.recife.api.application.port.input;

import com.saude.recife.api.domain.model.Agendamento;

public record ResultadoAgendamento(

        Agendamento agendamento,

        Long preTriagemId

) {
}