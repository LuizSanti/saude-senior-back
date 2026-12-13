package com.saude.recife.api.domain.exception;

public class PreTriagemJaVinculadaException extends RuntimeException {
    public PreTriagemJaVinculadaException() {
        super("Esta pré-triagem já está vinculada a um agendamento.");
    }
}
