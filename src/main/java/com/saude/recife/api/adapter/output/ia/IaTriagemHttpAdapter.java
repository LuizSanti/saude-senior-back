package com.saude.recife.api.adapter.output.ia;

import com.saude.recife.api.application.port.output.IaTriagemPort;
import com.saude.recife.api.domain.exception.PreTriagemIaIndisponivelException;
import com.saude.recife.api.domain.model.EntradaPreTriagem;
import com.saude.recife.api.domain.model.Especialidade;
import com.saude.recife.api.domain.model.SugestaoPreTriagemIA;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class IaTriagemHttpAdapter implements IaTriagemPort {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(IaTriagemHttpAdapter.class);
    private static final String SYSTEM_PROMPT = """
            Você oferece apenas orientação inicial, nunca diagnóstico ou prescrição.
            Sugira uma ou mais especialidades exclusivamente pelos IDs do catálogo
            enviado pelo sistema. Responda somente com JSON válido, sem Markdown,
            usando as chaves especialidadesIds (array de números), nivelPrioridade
            (BAIXA, MEDIA ou ALTA) e resumo (texto curto em português). Considere
            faixa etária, duração, intensidade e informações extras. Não invente IDs.
            """;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String apiUrl;
    private final String apiKey;
    private final String model;

    public IaTriagemHttpAdapter(
            ObjectMapper objectMapper,
            @Value("${app.ia-triagem.api-url:https://api.groq.com/openai/v1/chat/completions}")
            String apiUrl,
            @Value("${app.ia-triagem.api-key:}") String apiKey,
            @Value("${app.ia-triagem.model:llama-3.3-70b-versatile}") String model
    ) {
        this.objectMapper = objectMapper;
        this.apiUrl = apiUrl;
        this.apiKey = apiKey;
        this.model = model;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    @Override
    public SugestaoPreTriagemIA sugerir(
            EntradaPreTriagem entrada,
            List<Especialidade> catalogo
    ) {
        if (apiKey == null || apiKey.isBlank()) {
            LOGGER.warn("Pré-triagem por IA desabilitada: chave do provedor não configurada.");
            throw new PreTriagemIaIndisponivelException();
        }

        try {
            String corpo = objectMapper.writeValueAsString(Map.of(
                    "model", model,
                    "temperature", 0,
                    "response_format", Map.of("type", "json_object"),
                    "messages", List.of(
                            Map.of("role", "system", "content", SYSTEM_PROMPT),
                            Map.of("role", "user", "content", montarPrompt(entrada, catalogo))
                    )
            ));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(corpo))
                    .build();
            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOGGER.warn(
                        "Provedor de IA da pré-triagem respondeu com HTTP {}; usando fallback.",
                        response.statusCode()
                );
                throw new PreTriagemIaIndisponivelException();
            }

            ChatCompletion completion = objectMapper.readValue(
                    response.body(),
                    ChatCompletion.class
            );
            if (completion == null || completion.choices() == null
                    || completion.choices().isEmpty()) {
                LOGGER.warn(
                        "Provedor de IA da pré-triagem retornou resposta sem opções; usando fallback."
                );
                throw new PreTriagemIaIndisponivelException();
            }
            Choice choice = completion.choices().get(0);
            if (choice == null || choice.message() == null
                    || choice.message().content() == null) {
                LOGGER.warn(
                        "Provedor de IA da pré-triagem retornou conteúdo vazio; usando fallback."
                );
                throw new PreTriagemIaIndisponivelException();
            }
            return objectMapper.readValue(
                    choice.message().content(),
                    SugestaoPreTriagemIA.class
            );
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOGGER.warn("Chamada ao provedor de IA da pré-triagem foi interrompida; usando fallback.");
            throw new PreTriagemIaIndisponivelException(exception);
        } catch (IOException | JacksonException | IllegalArgumentException exception) {
            LOGGER.warn(
                    "Falha de comunicação ou formato na IA de pré-triagem ({}); usando fallback.",
                    exception.getClass().getSimpleName()
            );
            throw new PreTriagemIaIndisponivelException(exception);
        }
    }

    private String montarPrompt(
            EntradaPreTriagem entrada,
            List<Especialidade> catalogo
    ) throws JacksonException {
        String catalogoJson = objectMapper.writeValueAsString(
                catalogo.stream()
                        .map(especialidade -> Map.of(
                                "id", especialidade.getId(),
                                "nome", especialidade.getNome()
                        ))
                        .toList()
        );
        return """
                Catálogo autorizado (não use especialidades fora desta lista):
                %s
                Dados relatados pelo paciente:
                Descrição: %s
                Duração: %s
                Intensidade (1 a 5): %d
                Faixa etária: %s
                Informações extras: %s
                """.formatted(
                catalogoJson,
                entrada.descricao(),
                entrada.duracao(),
                entrada.intensidade(),
                entrada.faixaEtaria(),
                entrada.informacoesExtras()
        );
    }

    private record ChatCompletion(List<Choice> choices) {
    }

    private record Choice(Message message) {
    }

    private record Message(String content) {
    }

}
