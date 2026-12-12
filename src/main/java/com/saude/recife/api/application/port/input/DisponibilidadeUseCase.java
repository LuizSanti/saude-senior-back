package com.saude.recife.api.application.port.input;

import com.saude.recife.api.domain.model.Disponibilidade;
import com.saude.recife.api.domain.model.DisponibilidadeConsulta;

import java.time.LocalDate;
import java.util.List;
import java.time.LocalTime;

public interface DisponibilidadeUseCase {
    default List<DisponibilidadeConsulta> consultar(
            LocalDate data,
            Long clinicaId,
            Long especialidadeId,
            Long profissionalId
    ) {
        return consultar(data, clinicaId, especialidadeId, profissionalId, false);
    }

    List<DisponibilidadeConsulta> consultar(
            LocalDate data,
            Long clinicaId,
            Long especialidadeId,
            Long profissionalId,
            boolean demonstrativo
    );

    List<Disponibilidade> listarDoProfissional(String emailUsuario);

    List<Disponibilidade> criarParaProfissional(
            Long clinicaId,
            Long especialidadeId,
            LocalDate data,
            LocalTime horaInicio,
            LocalTime horaFim,
            String emailUsuario
    );

    void inativarDoProfissional(Long id, String emailUsuario);
    List<Disponibilidade> cadastrar(Long profissionalId, Long clinicaId,
            Long especialidadeId, LocalDate data, LocalTime horaInicio,
            LocalTime horaFim, String emailUsuario);

    void inativar(Long id, String emailUsuario);

}
