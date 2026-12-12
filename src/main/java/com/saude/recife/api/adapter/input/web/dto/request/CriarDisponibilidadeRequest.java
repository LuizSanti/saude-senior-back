package com.saude.recife.api.adapter.input.web.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;
import java.time.LocalTime;

public record CriarDisponibilidadeRequest(
        @NotNull @Positive Long clinicaId,
        @NotNull @Positive Long especialidadeId,
        @NotNull LocalDate data,
        @NotNull LocalTime horaInicio,
        @NotNull LocalTime horaFim
) {
}
