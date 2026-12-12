# KAN-24 | Cadastro de disponibilidade (RF10)

Card: https://saude-senior.atlassian.net/browse/KAN-24

Base: develop, commit `3b1cf253a0fa93d4ef8436dfb55e082930cf9330`.

## Contrato

- `POST /disponibilidades` (201): ADMIN ou PROFISSIONAL autenticado. Corpo JSON com `profissionalId`, `clinicaId`, `especialidadeId`, `data` (AAAA-MM-DD), `horaInicio` e `horaFim` (HH:mm). IDs positivos. O profissional deve ser o proprietário. ADMIN pode escolher um profissional ativo com conta ativa. O intervalo é dividido em horários de 30 minutos. Retorna lista de disponibilidades, com IDs, vínculos, data, horas, ativo e demonstrativo.
- `PATCH /disponibilidades/{id}/inativar` (204): ADMIN ou profissional proprietário. Sem corpo. Inativação lógica, idempotente. A consulta de agendamentos usa profissional e interseção de intervalos (não há FK direta à disponibilidade). Conservadoramente, qualquer agendamento, inclusive cancelado ou realizado, bloqueia a inativação de um horário ativo (409); alinhar esta interpretação na revisão.
- `GET /disponibilidades` permanece disponível para usuários autenticados. As rotas `/disponibilidades/profissional/me` GET/POST e `/disponibilidades/profissional/me/{id}` DELETE mantêm o contrato de sucesso anterior (200/200/204), agora com as mesmas proteções. Requisições que conflitam passam a retornar 409; acesso alheio retorna 403.
- 400: data ou intervalo inválido, duração não múltipla de 30, segundos fracionários, vínculo ausente/inativo, cadastro inválido. 401: não autenticado. 403: perfil ou proprietário não autorizado. 404: disponibilidade inexistente. 409: conflito.

## Segurança e persistência

O e-mail do solicitante vem da autenticação; não do corpo. O service verifica o perfil atual no banco e propriedade. As três relações profissional-clínica, profissional-especialidade, clínica-especialidade devem existir. O vínculo profissional-clínica deve estar ativo. O fuso segue `app.time-zone` (America/Recife por padrão). A migração abaixo impede sobreposições simultâneas inclusive entre clínicas distintas do mesmo profissional. O agendamento e a inativação usam a mesma trava pessimista da disponibilidade em transações; valide no PostgreSQL. Ao integrar KAN-46/estabilização, preserve a trava e a transação, as novas portas e as regras de autorização anteriores a `anyRequest()`.

## Migração obrigatória antes da homologação de concorrência

Execute em cópia local/homologação, após backup. Não use `docker compose down -v`, `ddl-auto=create` ou scripts de seed destrutivos. Confirme o banco, as permissões e o ambiente antes de aplicar. A migração não exclui dados e falha se houver sobreposições existentes. Coordene execução e janela de manutenção em produção (lock exclusivo). A restrição tem o mesmo nome da migração de estabilização, que não deve ser duplicada. Se existir restrição de mesmo nome, confira sua definição.

```sql
SELECT a.id_disponibilidade AS a, b.id_disponibilidade AS b,
       a.id_profissional, a.data
FROM public.disponibilidade a
JOIN public.disponibilidade b ON a.id_profissional = b.id_profissional
 AND a.data = b.data AND a.id_disponibilidade < b.id_disponibilidade
 AND a.hora_inicio < b.hora_fim AND b.hora_inicio < a.hora_fim
WHERE a.ativo AND b.ativo;
```

Resultado esperado: nenhuma linha. A partir da raiz do projeto no PowerShell:

```powershell
docker exec saude-recife-db pg_dump -U saude_user -d saude_recife -Fc -f /tmp/kan24-backup.dump
# Confira o exit code antes de prosseguir.
docker cp saude-recife-db:/tmp/kan24-backup.dump "$HOME\Downloads\kan24-backup.dump"
docker cp .\db\migracao_kan24_disponibilidade.sql saude-recife-db:/tmp/kan24.sql
docker exec saude-recife-db psql -U saude_user -d saude_recife -v ON_ERROR_STOP=1 -f /tmp/kan24.sql
```

Verifique a restrição:

```sql
SELECT conname, pg_get_constraintdef(oid)
FROM pg_constraint
WHERE conrelid = 'public.disponibilidade'::regclass
  AND conname = 'ex_disponibilidade_profissional_periodo';
```

## Testes

```powershell
.\mvnw.cmd "-Dtest=DisponibilidadeServiceTest,AgendamentoServiceTest,GlobalExceptionHandlerTest" test
.\mvnw.cmd clean verify
.\mvnw.cmd spring-boot:run
```

O PostgreSQL local deve estar ativo para o teste de contexto. Não execute o build contra banco de produção. Se falhar, confira `Caused by:` nos relatórios Surefire. Não ignore os testes.

### Bruno

Abra a coleção `bruno/SaudeRecifeAPI`, pasta KAN-24, ambiente local. Execute os requests individualmente, não a coleção em lote. Use contas e dados sintéticos; não salve credenciais/tokens nos arquivos versionados.

Variáveis: `baseUrl=http://localhost:8080`; `kan24EmailProfissional`, `kan24SenhaProfissional`, `kan24EmailAdmin`, `kan24SenhaAdmin`, `kan24EmailPaciente`, `kan24SenhaPaciente`; copie os tokens retornados para `kan24TokenProfissional`, `kan24TokenAdmin`, `kan24TokenPaciente` (variáveis secretas). IDs válidos: `kan24ProfissionalId`, `kan24ClinicaId`, `kan24EspecialidadeId`. Escolha `kan24Data` futura e intervalo livre `kan24Inicio`, `kan24Fim` (recomenda-se 2h). Para admin, outro intervalo livre `kan24InicioAdmin`, `kan24FimAdmin`. Configure `kan24OutroProfissionalId` diferente do proprietário, `kan24ClinicaSemVinculoId` de clínica ativa sem vínculo válido. Identifique IDs retornados: `kan24HorarioLivreId`, `kan24HorarioParaAgendarId` (distinto do livre), `kan24HorarioAdminId`, `kan24HorarioAlheioId` (outro profissional). Se necessário, crie o horário alheio via ADMIN com dados sintéticos e vínculos válidos. Use profissional não demonstrativo se quiser confirmar a consulta pública padrão.

Execute 01–03 (login 200), 04 (201), 05 (409 repetindo 04 sem alterar intervalo), 06 (201 admin em outro intervalo), 07–12 (403,403,401,400,400,400), 13 (200), 14 (204), 15 (403), 16 (201), 17 (409), 18 (204), 19 (200, horário inativo/ocupado ausente). Repita 14 para testar idempotência; teste PATCH com ID inexistente (404). Confira todos os retornos e registros. No teste 07 informe outro profissional real; no 15 use horário pertencente a outro profissional. No teste 12 use clínica ativa sem vínculo; teste também cada um dos outros dois vínculos ausentes.

### Concorrência local

Escolha um intervalo futuro de 30 minutos livre, diferente dos testes anteriores. O script abaixo é exclusivamente local e pede os tokens de teste sem mostrá-los; cria uma disponibilidade e pode criar um agendamento. Não repita no mesmo intervalo. Não faz exclusões automáticas.

```powershell
python .\tools\validar_kan24_concorrencia.py --profissional 1 --clinica 2 --especialidade 3 --data AAAA-MM-DD --hora 14:00
```

Substitua os IDs e a data por valores válidos. Deve retornar cadastro paralelo 201/409; corrida agendamento/inativação 201/409 ou 409/204. Confira os IDs impressos e a persistência antes de considerar aprovado. A migração precisa estar aplicada e a API executando a nova branch.

## Definição de pronto

- [ ] Build completo e testes específicos aprovados.
- [ ] Migração verificada e aplicada no ambiente de homologação.
- [ ] Bruno: perfis, vínculos, data, sobreposição, inativação.
- [ ] Concorrência e persistência verificadas.
- [ ] Rotas antigas do profissional testadas.
- [ ] Evidências sem dados pessoais/tokens anexadas ao Jira.
- [ ] PR para develop revisado, com alinhamento de segurança com Mariah.

Nenhuma validação de ambiente é considerada aprovada apenas pela existência do código.
