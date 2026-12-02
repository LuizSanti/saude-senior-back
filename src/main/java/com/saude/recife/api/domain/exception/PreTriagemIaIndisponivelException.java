package com.saude.recife.api.domain.exception;

public class PreTriagemIaIndisponivelException extends RuntimeException {
    public PreTriagemIaIndisponivelException() {
        super("A análise de IA não está disponível.");
    }

    public PreTriagemIaIndisponivelException(Throwable cause) {
        super("A análise de IA não está disponível.", cause);
    }
}
