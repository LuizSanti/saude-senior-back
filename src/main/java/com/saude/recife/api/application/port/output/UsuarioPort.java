package com.saude.recife.api.application.port.output;

import com.saude.recife.api.domain.model.TipoUsuario;
import com.saude.recife.api.domain.model.Usuario;

import java.util.List;
import java.util.Optional;

public interface UsuarioPort {

    Usuario salvar(Usuario usuario);

    Usuario atualizar(Usuario usuario);

    Optional<Usuario> atualizarPerfilAtivo(Long id, String nome, String telefone,
                                          TipoUsuario perfil);

    void desativar(Long id);

    Optional<Usuario> buscarPorEmail(String email);

    Optional<Usuario> buscarPorId(Long id);

    List<Usuario> listarTodos();

    boolean existePorEmail(String email);
}