package com.saude.recife.api.application.port.input;

import com.saude.recife.api.domain.model.ResultadoPreTriagem;

public interface PreTriagemUseCase {
    ResultadoPreTriagem analisar(
            String descricao,
            String duracao,
            int intensidade,
            String faixaEtaria,
            String informacoesExtras,
            String emailUsuario
    );
}
