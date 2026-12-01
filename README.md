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

## Estrutura do projeto

```text
saude-recife-back/
├── .mvn/
│   └── wrapper/
│       └── maven-wrapper.properties
├── db/
│   ├── schema.sql
│   ├── seed.sql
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
│       ├── adapter/input/web/exception/
│       ├── application/service/
│       └── domain/model/
├── Dockerfile
├── docker-compose.yml
├── mvnw
├── mvnw.cmd
├── pom.xml
├── contributing.md
└── README.md
