package com.saude.recife.api.domain.model;

import java.time.LocalDate;
import java.time.LocalTime;

public record DisponibilidadeConsulta(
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