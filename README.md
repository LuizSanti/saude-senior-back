# Saúde na Palma da Mão — Backend

API REST do Projeto Integrador **Saúde na Palma da Mão**, também referenciado como **Saúde Recife** nos materiais acadêmicos. O projeto tem como objetivo apoiar a consulta de informações de clínicas e profissionais de saúde, além do agendamento de consultas, com foco inicial no público idoso (60+ anos).

## Sobre o projeto

O sistema contempla o cadastro e a consulta de clínicas, profissionais de saúde, especialidades, pacientes e usuários, além de funcionalidades relacionadas à disponibilidade e ao gerenciamento de agendamentos.

A primeira entrega contempla o MVP Web (PWA), o backend e o banco de dados. A segunda entrega prevê a evolução para React Native e a inclusão de recursos de pré-triagem inteligente com IA.

**Repositórios relacionados:**
- Front-end PWA: [saude-recife-pwa](https://github.com/LuizSanti/saude-recife-pwa)
- Backend: [saude-recife-back](https://github.com/LuizSanti/saude-recife-back)

## Tecnologias utilizadas

- **Linguagem:** Java
- **Framework:** Spring Boot
- **Banco de dados:** PostgreSQL
- **ORM:** Spring Data JPA / Hibernate
- **Build:** Maven
- **Versionamento:** Git e GitHub
- **Hospedagem do backend:** Render
- **Hospedagem do front-end:** Vercel

## Demonstração de agendamento com a API

Os registros sintéticos usam `demonstrativo = true` em profissionais, disponibilidades e agendamentos. As consultas operacionais omitem esses dados por padrão. A demonstração pública consulta `GET /disponibilidades/demonstracao?data=AAAA-MM-DD&clinicaId=ID&especialidadeId=ID`, uma rota somente de leitura que sempre filtra horários demonstrativos ativos e não expõe agendas operacionais. A confirmação do agendamento continua simulada no navegador e não grava uma consulta.

Para preparar um banco existente, aplique `db/migracao_dados_demonstrativos.sql`, confirme as três contas de profissional ativas (`ana.costa@sauderecife.com.br`, `bruno.lima@sauderecife.com.br` e `carla.souza@sauderecife.com.br`) e então execute `db/seed_demo.sql`. O seed gera horários às 08:00, 10:00 e 14:00 em dias úteis nos próximos 60 dias corridos, evitando conflitos com disponibilidades e agendamentos confirmados, e verifica os vínculos, a quantidade mínima e a ausência de sobreposição. Se faltar uma conta ou vínculo, ou não houver horários suficientes, a transação falha. `db/verificar_seed_demo.sql` confere os critérios. Crie contas pela API para que as senhas sejam armazenadas pelo fluxo normal, nunca em SQL.

Agendamentos feitos a partir desses horários recebem a mesma marca demonstrativa e não aparecem nas listas normais do paciente, profissional ou administração. A resposta da criação ainda inclui o código de confirmação para validar o fluxo. Em produção, aplique a migração antes de publicar a versão da API que exige as novas colunas; só depois execute o seed. Revise e teste os scripts em um ambiente não produtivo antes de aplicá-los ao banco de produção.

## Pré-triagem

`POST /pre-triagens` exige um token de paciente e recebe `descricao`, `duracao`, `intensidade` (1 a 5), `faixaEtaria` e `informacoesExtras` opcional. A resposta contém `idPreTriagem`, uma lista `especialidades` com `id` e `nome`, `nivelPrioridade` (`BAIXA`, `MEDIA` ou `ALTA`), `resumo`, `origem` (`IA` ou `FALLBACK`) e `aviso`. A análise é uma orientação inicial, não um diagnóstico; sinais de alerta recebem prioridade alta e recomendação de atendimento imediato. A ausência, demora ou resposta inválida do provedor de IA aciona a recomendação local por palavras-chave e a pré-triagem continua sendo persistida.

Exemplo de requisição e resposta:

```json
{
  "descricao": "Tosse leve",
  "duracao": "um dia",
  "intensidade": 1,
  "faixaEtaria": "60 a 74 anos",
  "informacoesExtras": "Sem febre"
}
```

```json
{
  "idPreTriagem": 1,
  "especialidades": [
    { "id": 12, "nome": "Pneumologia" }
  ],
  "nivelPrioridade": "BAIXA",
  "resumo": "Pelos sintomas descritos, pode ser útil buscar orientação em Pneumologia. Esta sugestão não é um diagnóstico.",
  "origem": "FALLBACK",
  "aviso": "Esta é uma orientação inicial e não substitui avaliação de um profissional de saúde."
}
```

A integração usa a API Groq compatível com Chat Completions. Por padrão, utiliza `https://api.groq.com/openai/v1/chat/completions` e o modelo `llama-3.3-70b-versatile`; configure `IA_TRIAGEM_API_URL`, `IA_TRIAGEM_MODEL` e `IA_TRIAGEM_API_KEY` no ambiente do servidor. Nunca coloque a chave no repositório ou a compartilhe no chat. Sem chave, a API utiliza o fallback. Quando habilitada, a descrição de sintomas e os demais campos enviados são processados pela Groq; o backend não grava esses dados em logs. A pré-triagem da demonstração pública é intencionalmente simulada e não chama a IA.

Execute `db/pre_triagem.sql` depois dos scripts que criam `paciente` e `agendamento`, e use `db/pre_triagem_validacoes.sql` para conferir o schema e os vínculos sem expor descrições de sintomas. Antes de aplicar em produção, faça backup e valide a migração em uma cópia do banco.

As colunas de `pre_triagem` têm os seguintes propósitos:

- `id_pre_triagem`: identificador único gerado para cada pré-triagem.
- `id_paciente`: paciente autenticado a quem o resultado pertence.
- `descricao_sintomas`: descrição de sintomas fornecida pelo paciente.
- `duracao`: duração informada dos sintomas.
- `intensidade`: intensidade informada em escala de 1 a 5.
- `faixa_etaria`: faixa etária informada para contextualizar a orientação.
- `especialidades_sugeridas`: IDs de especialidades do catálogo separados por vírgula.
- `nivel_prioridade`: prioridade calculada como `BAIXA`, `MEDIA` ou `ALTA`.
- `resumo`: resumo da orientação inicial produzida pela IA ou pelo fallback.
- `origem`: indica se o resultado foi produzido por `IA` ou `FALLBACK`.
- `id_agendamento`: consulta associada, quando houver, ou `NULL`.
- `criado_em`: instante em que a pré-triagem foi salva.

### Casos de avaliação e fallback

`db/pre_triagem_casos.csv` contém 30 casos sintéticos em CSV separado por ponto e vírgula, que pode ser aberto em uma planilha. Inclui linguagem informal, especialidades esperadas/aceitáveis, prioridades e cinco sinais de alerta. `db/pre_triagem_mapa_fallback.csv` lista as palavras-chave normalizadas e os nomes exatos do catálogo; exames e procedimentos só são sugeridos quando o paciente informa que já foram solicitados. A orientação de urgência não substitui atendimento imediato.

Se nenhum termo corresponder a uma especialidade cadastrada, o fallback não escolhe um item arbitrário: retorna a lista vazia e orienta o paciente a tentar reformular os sintomas ou consultar o catálogo. Falhas e respostas inválidas do provedor são registradas sem sintomas, chave ou corpo da resposta; apenas códigos HTTP ou categorias técnicas são registrados.

O teste `./mvnw -Dtest=PreTriagemCasosFallbackTest test` executa os 30 casos contra o fallback local e o catálogo de `db/seed.sql`. Para medir a API, configure `PRE_TRIAGEM_TEST_TOKEN` com um token de paciente de teste e execute `python tools\avaliar_pre_triagem.py --base-url http://localhost:8080 --report db\pre_triagem_resultados.csv`. O script envia e persiste 30 pré-triagens; use somente banco local isolado ou staging com paciente de teste, nunca produção. Para staging remoto, acrescente `--allow-remote`. O relatório não inclui os textos dos sintomas. Um caso conta como aceito quando retorna pelo menos uma especialidade aceitável, não sugere especialidades fora do conjunto aceitável e acerta a prioridade; a meta é 80%.

## Estrutura do projeto

```text
saude-recife-back/
├── .mvn/
│   └── wrapper/
│       └── maven-wrapper.properties
├── db/
│   ├── schema.sql
│   ├── pre_triagem.sql
│   ├── pre_triagem_validacoes.sql
│   ├── pre_triagem_casos.csv
│   ├── pre_triagem_mapa_fallback.csv
│   ├── seed.sql
│   ├── seed_demo.sql
│   ├── migracao_dados_demonstrativos.sql
│   ├── verificar_seed_demo.sql
│   ├── dev_demo_disponibilidade.sql
│   ├── scrum15_disponibilidade.sql
│   ├── agenda.sql
│   ├── rf11_indice_parcial.sql
│   ├── agenda_validacoes.sql
│   ├── exames.sql
│   ├── dev_demo_exame.sql
│   └── migracao_agendamento_realizado.sql
├── docs/
├── bruno/
│   └── SaudeRecifeAPI/
│       └── environments/
│           └── local.yml
├── src/
│   ├── main/
│   │   ├── java/com/saude/recife/api/
│   │   │   ├── adapter/
│   │   │   │   ├── input/web/
│   │   │   │   │   ├── controller/
│   │   │   │   │   ├── dto/
│   │   │   │   │   │   ├── request/
│   │   │   │   │   │   └── response/
│   │   │   │   │   ├── exception/
│   │   │   │   │   └── mapper/
│   │   │   │   └── output/
│   │   │   │       ├── ia/
│   │   │   │       ├── persistence/
│   │   │   │       │   ├── adapter/
│   │   │   │       │   ├── entity/
│   │   │   │       │   ├── mapper/
│   │   │   │       │   ├── projection/
│   │   │   │       │   └── repository/
│   │   │   │       └── security/
│   │   │   ├── application/
│   │   │   │   ├── port/
│   │   │   │   │   ├── input/
│   │   │   │   │   └── output/
│   │   │   │   └── service/
│   │   │   ├── domain/
│   │   │   │   ├── exception/
│   │   │   │   └── model/
│   │   │   └── infrastructure/config/
│   │   │       └── security/
│   │   └── resources/
│   │       ├── application.properties
│   │       └── application-prod.properties
│   └── test/java/com/saude/recife/api/
│       ├── ApiApplicationTests.java
│       ├── adapter/output/ia/
│       ├── adapter/input/web/exception/
│       ├── application/service/
│       └── domain/model/
├── Dockerfile
├── docker-compose.yml
├── mvnw
├── mvnw.cmd
├── tools/
│   └── avaliar_pre_triagem.py
├── pom.xml
├── contributing.md
└── README.md
