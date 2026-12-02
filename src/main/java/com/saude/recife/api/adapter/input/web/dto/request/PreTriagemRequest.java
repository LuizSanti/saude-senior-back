package com.saude.recife.api.adapter.input.web.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PreTriagemRequest(
        @NotBlank
        @Size(max = 3000)
        String descricao,

        @NotBlank
        @Size(max = 120)
        String duracao,

        @Min(1)
        @Max(5)
        int intensidade,

        @NotBlank
        @Size(max = 30)
        String faixaEtaria,

        @Size(max = 1500)
        String informacoesExtras
) {
}
