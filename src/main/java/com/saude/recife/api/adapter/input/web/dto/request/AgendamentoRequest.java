package com.saude.recife.api.adapter.input.web.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AgendamentoRequest(

        @NotNull
        @Positive
        Long disponibilidadeId

) {
}