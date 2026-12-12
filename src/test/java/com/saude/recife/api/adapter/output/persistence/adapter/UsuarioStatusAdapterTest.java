package com.saude.recife.api.adapter.output.persistence.adapter;

import com.saude.recife.api.adapter.output.persistence.mapper.UsuarioPersistenceMapper;
import com.saude.recife.api.adapter.output.persistence.repository.UsuarioRepository;
import com.saude.recife.api.domain.model.TipoUsuario;
import com.saude.recife.api.domain.model.Usuario;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class UsuarioStatusAdapterTest {
    private final UsuarioRepository repository = mock(UsuarioRepository.class);
    private final UsuarioPersistenceMapper mapper = new UsuarioPersistenceMapper();
    private final UsuarioPersistenceAdapter adapter = new UsuarioPersistenceAdapter(repository, mapper);
    private Usuario usuario(boolean ativo, TipoUsuario perfil) {
        return new Usuario(1L,"Nome","teste@example.test","hash",null,perfil,ativo,LocalDateTime.now());
    }
    @Test void atualizacaoAdministrativaNaoRestauraContaDesativada() {
        when(repository.atualizarDadosAdministrativos(1L,"Nome",null,TipoUsuario.ADMIN)).thenReturn(1);
        when(repository.findById(1L)).thenReturn(Optional.of(mapper.paraEntity(usuario(false,TipoUsuario.ADMIN))));
        assertFalse(adapter.atualizar(usuario(true,TipoUsuario.ADMIN)).isAtivo());
        verify(repository,never()).save(any());
    }
    @Test void desativacaoAlteraSomenteEstadoAtivo() {
        when(repository.desativarPorId(1L)).thenReturn(1);
        adapter.desativar(1L);
        verify(repository).desativarPorId(1L);
        verify(repository,never()).save(any());
    }
    @Test void perfilObsoletoNaoGravaEntidade() {
        when(repository.atualizarPerfilAtivo(1L,"Nome",null,TipoUsuario.PACIENTE)).thenReturn(0);
        assertTrue(adapter.atualizarPerfilAtivo(1L,"Nome",null,TipoUsuario.PACIENTE).isEmpty());
        verify(repository,never()).save(any());
        verify(repository,never()).findById(anyLong());
    }
}
