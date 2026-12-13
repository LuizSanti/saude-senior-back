package com.saude.recife.api.domain.exception;

public class AcessoDisponibilidadeNegadoException extends RuntimeException {
    public AcessoDisponibilidadeNegadoException() {
        super("Você não possui permissão para alterar esta disponibilidade.");
    }
}
