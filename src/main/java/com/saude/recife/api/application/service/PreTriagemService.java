package com.saude.recife.api.application.service;

import com.saude.recife.api.application.port.input.PreTriagemUseCase;
import com.saude.recife.api.application.port.output.EspecialidadePort;
import com.saude.recife.api.application.port.output.IaTriagemPort;
import com.saude.recife.api.application.port.output.PacientePort;
import com.saude.recife.api.application.port.output.PreTriagemPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.domain.exception.PreTriagemIaIndisponivelException;
import com.saude.recife.api.domain.exception.UsuarioInativoException;
import com.saude.recife.api.domain.exception.UsuarioNaoEhPacienteException;
import com.saude.recife.api.domain.exception.UsuarioNaoEncontradoException;
import com.saude.recife.api.domain.exception.PacienteNaoEncontradoParaUsuarioException;
import com.saude.recife.api.domain.model.EntradaPreTriagem;
import com.saude.recife.api.domain.model.Especialidade;
import com.saude.recife.api.domain.model.EspecialidadeSugerida;
import com.saude.recife.api.domain.model.NivelPrioridade;
import com.saude.recife.api.domain.model.OrigemPreTriagem;
import com.saude.recife.api.domain.model.Paciente;
import com.saude.recife.api.domain.model.PreTriagem;
import com.saude.recife.api.domain.model.ResultadoPreTriagem;
import com.saude.recife.api.domain.model.SugestaoPreTriagemIA;
import com.saude.recife.api.domain.model.TipoUsuario;
import com.saude.recife.api.domain.model.Usuario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.Normalizer;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public class PreTriagemService implements PreTriagemUseCase {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(PreTriagemService.class);
    private static final String AVISO_PADRAO =
            "Esta é uma orientação inicial e não substitui avaliação de um profissional de saúde.";
    private static final String AVISO_URGENTE =
            "Sinais de alerta foram identificados. Procure atendimento de urgência imediatamente ou ligue 192 (SAMU). Esta orientação não substitui avaliação profissional.";
    private static final String RESUMO_URGENTE =
            "Os sintomas informados podem exigir avaliação imediata. Procure um serviço de urgência agora.";
    private static final String RESUMO_SEM_ESPECIALIDADE =
            "Não conseguimos identificar uma especialidade adequada com segurança a partir "
                    + "das informações fornecidas. Você pode tentar descrever os sintomas de "
                    + "outra forma ou consultar as especialidades disponíveis.";

    private static final List<String> SINAIS_DE_ALERTA = List.of(
            "dor no peito",
            "dor toracica",
            "falta de ar",
            "me falta o ar",
            "dificuldade para respirar",
            "nao consigo respirar",
            "desmaio",
            "perda de consciencia",
            "convulsao",
            "sangramento intenso",
            "fraqueza subita",
            "fraqueza de um lado do corpo",
            "paralisia",
            "fala enrolada",
            "dificuldade para falar",
            "rosto torto",
            "boca torta",
            "confusao subita",
            "reacao alergica grave"
    );

    private final UsuarioPort usuarioPort;
    private final PacientePort pacientePort;
    private final EspecialidadePort especialidadePort;
    private final PreTriagemPort preTriagemPort;
    private final IaTriagemPort iaTriagemPort;
    private final ZoneId zoneId;

    public PreTriagemService(
            UsuarioPort usuarioPort,
            PacientePort pacientePort,
            EspecialidadePort especialidadePort,
            PreTriagemPort preTriagemPort,
            IaTriagemPort iaTriagemPort,
            ZoneId zoneId
    ) {
        this.usuarioPort = usuarioPort;
        this.pacientePort = pacientePort;
        this.especialidadePort = especialidadePort;
        this.preTriagemPort = preTriagemPort;
        this.iaTriagemPort = iaTriagemPort;
        this.zoneId = zoneId;
    }

    @Override
    public ResultadoPreTriagem analisar(
            String descricao,
            String duracao,
            int intensidade,
            String faixaEtaria,
            String informacoesExtras,
            String emailUsuario
    ) {
        Paciente paciente = obterPacienteAutenticado(emailUsuario);
        List<Especialidade> catalogo = especialidadePort.listar().stream()
                .filter(Especialidade::isAtivo)
                .toList();
        if (catalogo.isEmpty()) {
            throw new IllegalStateException(
                    "Não há especialidades ativas para realizar a pré-triagem."
            );
        }

        EntradaPreTriagem entrada = new EntradaPreTriagem(
                descricao.trim(),
                duracao.trim(),
                intensidade,
                faixaEtaria.trim(),
                informacoesExtras == null ? "" : informacoesExtras.trim()
        );
        Optional<SugestaoPreTriagemIA> sugestaoIa = Optional.empty();

        if (!possuiSinalDeAlerta(entrada)) {
            try {
                SugestaoPreTriagemIA sugestao =
                        iaTriagemPort.sugerir(entrada, catalogo);
                if (sugestao == null) {
                    LOGGER.warn(
                            "Provedor de IA da pré-triagem retornou resposta vazia; usando fallback."
                    );
                } else {
                    sugestaoIa = Optional.of(sugestao);
                }
            } catch (PreTriagemIaIndisponivelException ignored) {
                // A indisponibilidade da IA faz parte do fluxo de fallback.
            }
        }

        ResultadoCalculado calculado = possuiSinalDeAlerta(entrada)
                ? calcularFallback(entrada, catalogo, true)
                : sugestaoIa
                        .flatMap(sugestao -> validarSugestaoIa(sugestao, catalogo))
                        .orElseGet(() -> calcularFallback(entrada, catalogo, false));

        PreTriagem salva = preTriagemPort.salvar(new PreTriagem(
                null,
                paciente.getId(),
                entrada.descricao(),
                entrada.duracao(),
                entrada.intensidade(),
                entrada.faixaEtaria(),
                calculado.especialidades().stream()
                        .map(Especialidade::getId)
                        .toList(),
                calculado.prioridade(),
                calculado.resumo(),
                calculado.origem(),
                null,
                OffsetDateTime.now(zoneId)
        ));

        return new ResultadoPreTriagem(
                salva.id(),
                calculado.especialidades().stream()
                        .map(especialidade -> new EspecialidadeSugerida(
                                especialidade.getId(),
                                especialidade.getNome()
                        ))
                        .toList(),
                salva.nivelPrioridade(),
                salva.resumo(),
                salva.origem(),
                salva.nivelPrioridade() == NivelPrioridade.ALTA
                        && possuiSinalDeAlerta(entrada)
                        ? AVISO_URGENTE
                        : AVISO_PADRAO
        );
    }

    private Paciente obterPacienteAutenticado(String emailUsuario) {
        Usuario usuario = usuarioPort.buscarPorEmail(emailUsuario)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(emailUsuario));
        if (!usuario.isAtivo()) {
            throw new UsuarioInativoException();
        }
        if (usuario.getTipoUsuario() != TipoUsuario.PACIENTE) {
            throw new UsuarioNaoEhPacienteException(usuario.getId());
        }
        return pacientePort.buscarPorUsuario(usuario.getId())
                .orElseThrow(() ->
                        new PacienteNaoEncontradoParaUsuarioException(usuario.getId())
                );
    }

    private Optional<ResultadoCalculado> validarSugestaoIa(
            SugestaoPreTriagemIA sugestao,
            List<Especialidade> catalogo
    ) {
        if (sugestao.nivelPrioridade() == null
                || sugestao.resumo() == null
                || sugestao.resumo().isBlank()
                || sugestao.resumo().length() > 1000
                || sugestao.especialidadesIds() == null) {
            LOGGER.warn(
                    "Resposta da IA de pré-triagem não passou na validação; usando fallback."
            );
            return Optional.empty();
        }

        Set<Long> idsPermitidos = new LinkedHashSet<>(sugestao.especialidadesIds());
        List<Especialidade> encontradas = catalogo.stream()
                .filter(especialidade -> idsPermitidos.contains(especialidade.getId()))
                .toList();
        if (encontradas.isEmpty()) {
            LOGGER.warn(
                    "IA de pré-triagem não sugeriu especialidade ativa do catálogo; usando fallback."
            );
            return Optional.empty();
        }

        return Optional.of(new ResultadoCalculado(
                encontradas,
                sugestao.nivelPrioridade(),
                sugestao.resumo().trim(),
                OrigemPreTriagem.IA
        ));
    }

    private ResultadoCalculado calcularFallback(
            EntradaPreTriagem entrada,
            List<Especialidade> catalogo,
            boolean urgente
    ) {
        String texto = normalizar(
                entrada.descricao() + " " + entrada.informacoesExtras()
        );
        List<String> termosEspeciais = termosParaEspecialidade(texto);
        List<Especialidade> sugeridas = catalogo.stream()
                .filter(especialidade -> contemTermo(
                        normalizar(especialidade.getNome()),
                        termosEspeciais
                ))
                .toList();

        return new ResultadoCalculado(
                sugeridas,
                urgente
                        ? NivelPrioridade.ALTA
                        : entrada.intensidade() >= 4
                                ? NivelPrioridade.MEDIA
                                : NivelPrioridade.BAIXA,
                urgente
                        ? RESUMO_URGENTE
                        : sugeridas.isEmpty()
                                ? RESUMO_SEM_ESPECIALIDADE
                                : criarResumoFallback(sugeridas),
                OrigemPreTriagem.FALLBACK
        );
    }

    private List<String> termosParaEspecialidade(String texto) {
        List<String> termos = new ArrayList<>();
        adicionarSeContem(texto, termos, "alergia dermatologica",
                "coceira na pele", "manchas vermelhas", "urticaria");
        adicionarSeContem(texto, termos, "alergia respiratoria",
                "espirros", "coriza", "nariz entupido", "rinite");
        adicionarSeContem(texto, termos, "assistencia social",
                "sem apoio familiar", "dificuldade para acessar tratamento",
                "preciso de apoio social", "dificuldade para conseguir medicamentos");
        adicionarSeContem(texto, termos, "cardiologia",
                "palpitacao", "pressao alta", "coracao acelerado", "desmaio",
                "dor no peito", "aperto no peito");
        adicionarSeContem(texto, termos, "colonoscopia",
                "colonoscopia solicitada", "pedido de colonoscopia");
        adicionarSeContem(texto, termos, "ecocardiograma",
                "ecocardiograma solicitado", "pedido de ecocardiograma",
                "solicitou ecocardiograma");
        adicionarSeContem(texto, termos, "endocrinologia",
                "diabetes", "glicose alta", "tireoide", "hormonio");
        adicionarSeContem(texto, termos, "endoscopia",
                "endoscopia solicitada", "pedido de endoscopia");
        adicionarSeContem(texto, termos, "enfermagem (estomatologia)",
                "afta na lingua", "ferida na boca", "lesao na lingua", "aftas");
        adicionarSeContem(texto, termos, "ergometria",
                "ergometria solicitada", "teste ergometrico solicitado",
                "pedido de ergometria", "pediu teste ergometrico");
        adicionarSeContem(texto, termos, "fisioterapia",
                "dor muscular", "reabilitacao", "recuperar movimento");
        adicionarSeContem(texto, termos, "fisioterapia respiratoria infantil",
                "fisioterapia respiratoria infantil",
                "encaminhamento para fisioterapia respiratoria infantil");
        adicionarSeContem(texto, termos, "fonoaudiologia",
                "rouquidao", "dificuldade para engolir", "atraso na fala",
                "gagueira", "perda da voz");
        adicionarSeContem(texto, termos, "imunologia para alergias",
                "investigar alergia", "alergia recorrente", "reacao alergica grave");
        adicionarSeContem(texto, termos, "nefrologia",
                "doenca renal", "urina espumosa", "inchaco nas pernas");
        adicionarSeContem(texto, termos, "neurologia",
                "enxaqueca", "dor de cabeca", "formigamento", "tontura",
                "convulsao", "fala enrolada", "fraqueza de um lado do corpo",
                "rosto torto");
        adicionarSeContem(texto, termos, "nutricao",
                "orientacao alimentar", "orientacao nutricional",
                "perda de peso sem explicacao", "alimentacao");
        adicionarSeContem(texto, termos, "ortopedia",
                "dor persistente no joelho", "dor no joelho", "dor no ombro",
                "dor nas costas", "dor na coluna", "dor nas articulacoes",
                "fratura", "torcao");
        adicionarSeContem(texto, termos, "pneumologia",
                "tosse", "falta de ar", "me falta o ar", "chiado no peito",
                "respiracao");
        adicionarSeContem(texto, termos, "psicologia",
                "estresse", "ansiedade leve", "sobrecarga emocional");
        adicionarSeContem(texto, termos, "psicoterapia",
                "quero fazer psicoterapia", "quero fazer terapia", "psicoterapia", "luto");
        adicionarSeContem(texto, termos, "psiquiatria",
                "insonia", "to sem dormir", "nao consigo dormir", "crise de panico",
                "ansiedade intensa");
        adicionarSeContem(texto, termos, "radiologia",
                "raio-x solicitado", "radiografia solicitada",
                "exame de imagem solicitado", "solicitou uma radiografia");
        adicionarSeContem(texto, termos, "reumatologia",
                "rigidez nas articulacoes pela manha", "dor articular persistente",
                "dor em varias articulacoes");
        adicionarSeContem(texto, termos, "terapia ocupacional",
                "dificuldade para vestir-se", "dificuldade para se vestir",
                "dificuldade nas atividades do dia a dia", "atividades diarias");
        adicionarSeContem(texto, termos, "teste alergico inalante e contato",
                "teste alergico inalante", "teste alergico de contato",
                "pedido de teste alergico");
        adicionarSeContem(texto, termos, "ultrassonografia",
                "ultrassonografia solicitada", "pedido de ultrassom");
        adicionarSeContem(texto, termos, "urologia",
                "ardor ao urinar", "dor ao urinar", "dificuldade para urinar",
                "sangue na urina");
        return termos;
    }

    private void adicionarSeContem(
            String texto,
            List<String> termos,
            String especialidade,
            String... palavrasChave
    ) {
        for (String palavra : palavrasChave) {
            if (texto.contains(palavra)) {
                termos.add(especialidade);
                return;
            }
        }
    }

    private boolean contemTermo(String nome, List<String> termos) {
        return termos.contains(nome);
    }

    private boolean possuiSinalDeAlerta(EntradaPreTriagem entrada) {
        String texto = normalizar(
                entrada.descricao() + " " + entrada.informacoesExtras()
        );
        if (texto.contains("nao consigo respirar")) {
            return true;
        }
        for (String sinal : SINAIS_DE_ALERTA) {
            int inicio = texto.indexOf(sinal);
            while (inicio >= 0) {
                if (!estaNegado(texto, inicio)) {
                    return true;
                }
                inicio = texto.indexOf(sinal, inicio + sinal.length());
            }
        }
        return false;
    }

    private boolean estaNegado(String texto, int inicioSinal) {
        String prefixo = texto.substring(0, inicioSinal).trim();
        int inicioFrase = Math.max(
                Math.max(prefixo.lastIndexOf(','), prefixo.lastIndexOf(';')),
                Math.max(prefixo.lastIndexOf('.'), Math.max(
                        prefixo.lastIndexOf('!'),
                        prefixo.lastIndexOf('?')
                ))
        );
        prefixo = prefixo.substring(inicioFrase + 1).trim();
        String[] palavras = prefixo.split("\\s+");
        int inicio = Math.max(0, palavras.length - 4);
        for (int indice = inicio; indice < palavras.length; indice++) {
            if (Set.of("nao", "sem", "nega", "negou").contains(palavras[indice])) {
                return true;
            }
        }
        return false;
    }

    private String criarResumoFallback(List<Especialidade> especialidades) {
        String nomes = especialidades.stream()
                .map(Especialidade::getNome)
                .reduce((a, b) -> a + ", " + b)
                .orElse("Clínica Geral");
        return "Pelos sintomas descritos, pode ser útil buscar orientação em "
                + nomes
                + ". Esta sugestão não é um diagnóstico.";
    }

    private String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    private record ResultadoCalculado(
            List<Especialidade> especialidades,
            NivelPrioridade prioridade,
            String resumo,
            OrigemPreTriagem origem
    ) {
    }
}
