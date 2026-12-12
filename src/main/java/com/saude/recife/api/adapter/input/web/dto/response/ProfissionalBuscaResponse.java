package com.saude.recife.api.adapter.input.web.dto.response;

import java.util.List;

public record ProfissionalBuscaResponse(
        Long id,
        String nome,
        String conselho,
        String registroProfissional,
        String ufRegistro,
        List<VinculoResponse> clinicas,
        List<VinculoResponse> especialidades
) {

    public record VinculoResponse(
            Long id,
            String nome
    ) {
    }
}