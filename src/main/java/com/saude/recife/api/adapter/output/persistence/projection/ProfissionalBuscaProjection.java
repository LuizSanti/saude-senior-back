package com.saude.recife.api.adapter.output.persistence.projection;

public interface ProfissionalBuscaProjection {

    Long getId();

    String getNome();

    String getConselho();

    String getRegistroProfissional();

    String getUfRegistro();

    Long getClinicaId();

    String getClinicaNome();

    Long getEspecialidadeId();

    String getEspecialidadeNome();
}