package com.saude.recife.api.domain.exception;

public class PreTriagemNaoEncontradaException
        extends RuntimeException {

    public PreTriagemNaoEncontradaException(
            Long idPreTriagem) {

        super(
                "Pré-triagem não encontrada para o paciente autenticado."
        );
    }
}