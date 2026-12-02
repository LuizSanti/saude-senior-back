package com.saude.recife.api.application.service;

import com.saude.recife.api.application.port.output.EspecialidadePort;
import com.saude.recife.api.application.port.output.IaTriagemPort;
import com.saude.recife.api.application.port.output.PacientePort;
import com.saude.recife.api.application.port.output.PreTriagemPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.domain.exception.PreTriagemIaIndisponivelException;
import com.saude.recife.api.domain.model.Especialidade;
import com.saude.recife.api.domain.model.NivelPrioridade;
import com.saude.recife.api.domain.model.OrigemPreTriagem;
import com.saude.recife.api.domain.model.Paciente;
import com.saude.recife.api.domain.model.PreTriagem;
import com.saude.recife.api.domain.model.TipoUsuario;
import com.saude.recife.api.domain.model.Usuario;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PreTriagemCasosFallbackTest {

    private static final String EMAIL = "paciente@example.test";
    private static final long ID_PACIENTE = 23L;
    private static final Pattern ESPECIALIDADE_SEED = Pattern.compile(
            "INSERT INTO public\\.especialidade .* VALUES \\('([0-9]+)', '([^']+)',"
    );

    @TestFactory
    Stream<DynamicTest> fallbackRecommendationsMatchTheVersionedCases() throws IOException {
        List<Especialidade> catalogo = carregarCatalogo();
        return Files.readAllLines(
                        Path.of("db", "pre_triagem_casos.csv"),
                        StandardCharsets.UTF_8
                )
                .stream()
                .skip(1)
                .filter(linha -> !linha.isBlank())
                .map(linha -> Caso.parse(linha))
                .map(caso -> DynamicTest.dynamicTest(
                        "caso " + caso.id() + ": " + caso.descricao(),
                        () -> validarCaso(caso, catalogo)
                ));
    }

    private void validarCaso(Caso caso, List<Especialidade> catalogo) {
        UsuarioPort usuarioPort = mock(UsuarioPort.class);
        PacientePort pacientePort = mock(PacientePort.class);
        EspecialidadePort especialidadePort = mock(EspecialidadePort.class);
        PreTriagemPort preTriagemPort = mock(PreTriagemPort.class);
        IaTriagemPort iaTriagemPort = mock(IaTriagemPort.class);

        when(usuarioPort.buscarPorEmail(EMAIL)).thenReturn(Optional.of(
                new Usuario(
                        12L, "Paciente Teste", EMAIL, "hash", null,
                        TipoUsuario.PACIENTE, true, LocalDateTime.now()
                )
        ));
        when(pacientePort.buscarPorUsuario(12L)).thenReturn(Optional.of(
                new Paciente(ID_PACIENTE, "12345678901", LocalDate.of(1960, 1, 1),
                        null, null, 12L)
        ));
        when(especialidadePort.listar()).thenReturn(catalogo);
        when(iaTriagemPort.sugerir(any(), any()))
                .thenThrow(new PreTriagemIaIndisponivelException());
        when(preTriagemPort.salvar(any())).thenAnswer(invocation -> {
            PreTriagem entrada = invocation.getArgument(0);
            return new PreTriagem(
                    51L,
                    entrada.idPaciente(),
                    entrada.descricaoSintomas(),
                    entrada.duracao(),
                    entrada.intensidade(),
                    entrada.faixaEtaria(),
                    entrada.especialidadesSugeridas(),
                    entrada.nivelPrioridade(),
                    entrada.resumo(),
                    entrada.origem(),
                    entrada.idAgendamento(),
                    entrada.criadoEm()
            );
        });

        PreTriagemService service = new PreTriagemService(
                usuarioPort,
                pacientePort,
                especialidadePort,
                preTriagemPort,
                iaTriagemPort,
                ZoneId.of("America/Recife")
        );
        var resultado = service.analisar(
                caso.descricao(),
                caso.duracao(),
                caso.intensidade(),
                caso.faixaEtaria(),
                null,
                EMAIL
        );

        List<String> sugeridas = resultado.especialidades().stream()
                .map(especialidade -> normalizar(especialidade.nome()))
                .toList();
        assertEquals(caso.esperadas(), sugeridas, "Especialidades do fallback");
        assertTrue(caso.aceitaveis().containsAll(sugeridas),
                "O fallback sugeriu especialidade fora do conjunto aceitável");
        assertEquals(NivelPrioridade.valueOf(caso.prioridade()), resultado.nivelPrioridade());
        assertEquals(OrigemPreTriagem.FALLBACK, resultado.origem());
    }

    private List<Especialidade> carregarCatalogo() throws IOException {
        return Files.readAllLines(Path.of("db", "seed.sql"), StandardCharsets.UTF_8)
                .stream()
                .map(ESPECIALIDADE_SEED::matcher)
                .filter(Matcher::find)
                .map(matcher -> new Especialidade(
                        Long.parseLong(matcher.group(1)),
                        matcher.group(2),
                        null,
                        true
                ))
                .toList();
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    private record Caso(
            String id,
            String descricao,
            String duracao,
            int intensidade,
            String faixaEtaria,
            List<String> esperadas,
            List<String> aceitaveis,
            String prioridade
    ) {
        private static Caso parse(String linha) {
            String[] colunas = linha.split(";", -1);
            if (colunas.length != 8) {
                throw new IllegalArgumentException(
                        "Linha de caso inválida: esperado 8 colunas, recebido "
                                + colunas.length
                );
            }
            return new Caso(
                    colunas[0],
                    colunas[1],
                    colunas[2],
                    Integer.parseInt(colunas[3]),
                    colunas[4],
                    nomes(colunas[5]),
                    nomes(colunas[6]),
                    colunas[7]
            );
        }

        private static List<String> nomes(String coluna) {
            return Arrays.stream(coluna.split("\\|"))
                    .map(PreTriagemCasosFallbackTest::normalizar)
                    .toList();
        }
    }
}
