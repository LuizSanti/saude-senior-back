package com.saude.recife.api.application.service;

import com.saude.recife.api.application.port.output.ProfissionalPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.domain.model.ProfissionalBusca;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProfissionalBuscaServiceTest {

    private final ProfissionalPort profissionalPort =
            mock(ProfissionalPort.class);

    private final UsuarioPort usuarioPort =
            mock(UsuarioPort.class);

    private final ProfissionalService service =
            new ProfissionalService(
                    profissionalPort,
                    usuarioPort
            );

    private final ProfissionalBusca joao =
            new ProfissionalBusca(
                    1L,
                    "João Silva",
                    "CRM",
                    "123",
                    "PE",
                    List.of(),
                    List.of()
            );

    private final ProfissionalBusca maria =
            new ProfissionalBusca(
                    2L,
                    "Maria Souza",
                    "CRM",
                    "456",
                    "PE",
                    List.of(),
                    List.of()
            );

    @Test
    void buscaSemAcentoComFiltrosCombinados() {

        when(profissionalPort.buscar(3L, 4L))
                .thenReturn(List.of(joao, maria));

        var resultado = service.buscar(
                " JOAO ",
                3L,
                4L
        );

        assertEquals(List.of(joao), resultado);

        verify(profissionalPort).buscar(3L, 4L);
    }

    @Test
    void deveBuscarSemFiltros() {

        when(profissionalPort.buscar(null, null))
                .thenReturn(List.of(joao, maria));

        assertEquals(
                List.of(joao, maria),
                service.buscar(null, null, null)
        );

        assertEquals(
                List.of(joao, maria),
                service.buscar(" ", null, null)
        );
    }

    @Test
    void deveRetornarListaVazia() {

        when(profissionalPort.buscar(null, null))
                .thenReturn(List.of(joao, maria));

        assertTrue(
                service.buscar(
                        "Inexistente",
                        null,
                        null
                ).isEmpty()
        );
    }
}