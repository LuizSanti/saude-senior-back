package com.saude.recife.api.adapter.output.persistence.adapter;

import com.saude.recife.api.domain.model.TipoUsuario;
import com.saude.recife.api.adapter.output.persistence.entity.UsuarioEntity;
import com.saude.recife.api.adapter.output.persistence.mapper.UsuarioPersistenceMapper;
import com.saude.recife.api.adapter.output.persistence.repository.UsuarioRepository;
import com.saude.recife.api.domain.model.Usuario;
import com.saude.recife.api.application.port.output.UsuarioPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.saude.recife.api.domain.exception.UsuarioNaoEncontradoException;

import java.util.List;
import java.util.Optional;

@Component
public class UsuarioPersistenceAdapter implements UsuarioPort {

    private final UsuarioRepository usuarioRepository;
    private final UsuarioPersistenceMapper mapper;

    public UsuarioPersistenceAdapter(UsuarioRepository usuarioRepository,
                                     UsuarioPersistenceMapper mapper) {
        this.usuarioRepository = usuarioRepository;
        this.mapper = mapper;
    }

    @Override
    public Usuario salvar(Usuario usuario) {
        UsuarioEntity entity = mapper.paraEntity(usuario);
        UsuarioEntity salvo = usuarioRepository.save(entity);
        return mapper.paraDomain(salvo);
    }

    @Override
    public Optional<Usuario> buscarPorEmail(String email) {
        return usuarioRepository.findByEmail(email)
                .map(mapper::paraDomain);
    }

    @Override
    public Optional<Usuario> buscarPorId(Long id) {
        return usuarioRepository.findById(id)
                .map(mapper::paraDomain);
    }

    @Override
    public boolean existePorEmail(String email) {
        return usuarioRepository.existsByEmail(email);
    }

    @Override
    @Transactional
    public Usuario atualizar(Usuario usuario) {
        int alterados = usuarioRepository.atualizarDadosAdministrativos(usuario.getId(), usuario.getNome(),
                usuario.getTelefone(), usuario.getTipoUsuario());
        if (alterados != 1) {
            throw new UsuarioNaoEncontradoException(usuario.getId());
        }
        return buscarPorId(usuario.getId())
                .orElseThrow(() -> new UsuarioNaoEncontradoException(usuario.getId()));
    }

    @Override
    @Transactional
    public Optional<Usuario> atualizarPerfilAtivo(Long id, String nome, String telefone,
                                                   TipoUsuario perfil) {
        if (usuarioRepository.atualizarPerfilAtivo(id, nome, telefone, perfil) != 1) {
            return Optional.empty();
        }
        return buscarPorId(id);
    }

    @Override
    @Transactional
    public void desativar(Long id) {
        if (usuarioRepository.desativarPorId(id) != 1) {
            throw new UsuarioNaoEncontradoException(id);
        }
    }

    @Override
    public List<Usuario> listarTodos() {
        return usuarioRepository.findAll().stream()
                .map(mapper::paraDomain)
                .toList();
    }
}
