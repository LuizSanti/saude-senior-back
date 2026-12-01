package com.saude.recife.api.adapter.output.persistence.projection;

import java.time.LocalDate;
import java.time.LocalTime;

public interface DisponibilidadeDetalhadaProjection {

    Long getId();

    LocalDate getData();

    LocalTime getHoraInicio();

    LocalTime getHoraFim();

    Long getClinicaId();

    String getClinicaNome();

    Long getProfissionalId();

    String getProfissionalNome();

    Long getEspecialidadeId();

    String getEspecialidadeNome();

    boolean getDemonstrativo();
}