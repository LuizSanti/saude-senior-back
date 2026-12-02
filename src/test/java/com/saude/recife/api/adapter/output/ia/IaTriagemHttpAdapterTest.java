package com.saude.recife.api.adapter.output.ia;

import com.saude.recife.api.domain.exception.PreTriagemIaIndisponivelException;
import com.saude.recife.api.domain.model.EntradaPreTriagem;
import com.saude.recife.api.domain.model.Especialidade;
import com.saude.recife.api.domain.model.NivelPrioridade;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IaTriagemHttpAdapterTest {

    @Test
    void parsesJsonResponseFromTheConfiguredProvider() throws Exception {
        String conteudo = """
                {"especialidadesIds":[2],"nivelPrioridade":"MEDIA","resumo":"Pode ser útil conversar com um profissional."}
                """.trim();
        String resposta = """
                {"choices":[{"message":{"content":"%s"}}]}
                """.formatted(conteudo.replace("\"", "\\\""));
        HttpServer server = servidor(resposta);

        try {
            IaTriagemHttpAdapter adapter = adapter(server, "test-key");
            var resultado = adapter.sugerir(entrada(), catalogo());

            assertEquals(List.of(2L), resultado.especialidadesIds());
            assertEquals(NivelPrioridade.MEDIA, resultado.nivelPrioridade());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportsInvalidProviderJsonSoTheServiceCanUseFallback() throws Exception {
        String resposta = """
                {"choices":[{"message":{"content":"not valid json"}}]}
                """;
        HttpServer server = servidor(resposta);

        try {
            IaTriagemHttpAdapter adapter = adapter(server, "test-key");

            assertThrows(
                    PreTriagemIaIndisponivelException.class,
                    () -> adapter.sugerir(entrada(), catalogo())
            );
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportsMissingApiKeyWithoutSendingARequest() {
        IaTriagemHttpAdapter adapter = new IaTriagemHttpAdapter(
                new ObjectMapper(),
                "http://127.0.0.1:1",
                "",
                "test-model"
        );

        assertThrows(
                PreTriagemIaIndisponivelException.class,
                () -> adapter.sugerir(entrada(), catalogo())
        );
    }

    @Test
    void timesOutProviderRequestsAfterAboutTenSeconds() throws Exception {
        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );
        server.createContext("/", exchange -> {
            try {
                Thread.sleep(12_000);
                exchange.sendResponseHeaders(200, 0);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });
        server.start();

        try {
            IaTriagemHttpAdapter adapter = adapter(server, "test-key");
            long inicio = System.nanoTime();

            assertThrows(
                    PreTriagemIaIndisponivelException.class,
                    () -> adapter.sugerir(entrada(), catalogo())
            );

            long duracaoMillis = Duration.ofNanos(
                    System.nanoTime() - inicio
            ).toMillis();
            assertTrue(duracaoMillis >= 8_000);
            assertTrue(duracaoMillis < 13_000);
        } finally {
            server.stop(0);
        }
    }

    private HttpServer servidor(String resposta) throws Exception {
        byte[] corpo = resposta.getBytes(StandardCharsets.UTF_8);
        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );
        server.createContext("/", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, corpo.length);
            exchange.getResponseBody().write(corpo);
            exchange.close();
        });
        server.start();
        return server;
    }

    private IaTriagemHttpAdapter adapter(HttpServer server, String apiKey) {
        return new IaTriagemHttpAdapter(
                new ObjectMapper(),
                "http://127.0.0.1:" + server.getAddress().getPort(),
                apiKey,
                "test-model"
        );
    }

    private EntradaPreTriagem entrada() {
        return new EntradaPreTriagem(
                "Tosse leve",
                "um dia",
                1,
                "30 a 44 anos",
                ""
        );
    }

    private List<Especialidade> catalogo() {
        return List.of(
                new Especialidade(1L, "Clínica Geral", null, true),
                new Especialidade(2L, "Pneumologia", null, true)
        );
    }
}
