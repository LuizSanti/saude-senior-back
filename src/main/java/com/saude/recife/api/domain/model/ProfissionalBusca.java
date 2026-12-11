package com.saude.recife.api.domain.model;

import java.util.List;

public record ProfissionalBusca(
        Long id,
        String nome,
        String conselho,
        String registroProfissional,
        String ufRegistro,
        List<Vinculo> clinicas,
        List<Vinculo> especialidades
) {

    public ProfissionalBusca {
        clinicas = List.copyOf(clinicas);
        especialidades = List.copyOf(especialidades);
    }

    public record Vinculo(
            Long id,
            String nome
    ) {
    }
}