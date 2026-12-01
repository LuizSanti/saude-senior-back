package com.saude.recife.api.adapter.input.web.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;

public record DisponibilidadeConsultaResponse(
        Long id,
        LocalDate data,
        LocalTime horaInicio,
        LocalTime horaFim,
        Long clinicaId,
        String clinicaNome,
        Long profissionalId,
        String profissionalNome,
        Long especialidadeId,
        String especialidadeNome,
        boolean demonstrativo
) {
}