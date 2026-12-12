package com.saude.recife.api.domain.exception;

public class ConflitoDisponibilidadeException extends RuntimeException {
    public ConflitoDisponibilidadeException(String mensagem) {
        super(mensagem);
    }
}
