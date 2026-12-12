package com.saude.recife.api.application.service;
import com.saude.recife.api.application.port.output.*;
import com.saude.recife.api.domain.exception.UsuarioInativoException;
import com.saude.recife.api.domain.model.*;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class UsuarioPerfilServiceTest {
    final UsuarioPort port = mock(UsuarioPort.class);
    final UsuarioService service = new UsuarioService(port, mock(CriptografiaPort.class));
    @Test void editaSomentePorOperacaoDePerfil() {
        var usuario = new Usuario(1L,"Nome novo","teste@example.test","hash",null,TipoUsuario.PACIENTE,true,LocalDateTime.now());
        when(port.atualizarPerfilAtivo(1L,"Nome novo",null,TipoUsuario.PACIENTE)).thenReturn(Optional.of(usuario));
        assertEquals(usuario,service.atualizarMeuPerfil(1L,"Nome novo",null,TipoUsuario.PACIENTE));
        verify(port,never()).atualizar(any()); verify(port,never()).salvar(any());
    }
    @Test void perfilAlteradoOuContaDesativadaNaoPodeSerSobrescrito() {
        when(port.atualizarPerfilAtivo(1L,"Nome novo",null,TipoUsuario.PACIENTE)).thenReturn(Optional.empty());
        assertThrows(UsuarioInativoException.class, () -> service.atualizarMeuPerfil(1L,"Nome novo",null,TipoUsuario.PACIENTE));
        verify(port,never()).atualizar(any());
    }
}
