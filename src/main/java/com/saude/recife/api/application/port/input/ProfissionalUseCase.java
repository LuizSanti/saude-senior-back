package com.saude.recife.api.application.port.input;

import com.saude.recife.api.domain.model.Profissional;
import com.saude.recife.api.domain.model.ProfissionalBusca;

import java.util.List;

public interface ProfissionalUseCase {

    Profissional cadastrar(
            String cpf,
            String conselho,
            String registroProfissional,
            String ufRegistro,
            Long idUsuario
    );

    Profissional buscarPorId(Long id);

    Profissional buscarPorUsuario(Long idUsuario);

    List<Profissional> listar();

    List<Profissional> listar(boolean demonstrativo);

    Profissional atualizar(
            Long id,
            String cpf,
            String conselho,
            String registroProfissional,
            String ufRegistro
    );

    void inativar(Long id);

    List<ProfissionalBusca> buscar(
            String nome,
            Long clinicaId,
            Long especialidadeId
    );
}