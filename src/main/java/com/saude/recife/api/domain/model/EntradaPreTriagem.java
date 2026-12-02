package com.saude.recife.api.domain.model;

public record EntradaPreTriagem(
        String descricao,
        String duracao,
        int intensidade,
        String faixaEtaria,
        String informacoesExtras
) {
}
