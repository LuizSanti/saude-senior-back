-- Executar no PostgreSQL de homologação/local, não altera registros.
-- psql -v agendamento_id=123 -v triagem_id=456 -f tools/validar_persistencia.sql
-- Substituir pelos IDs SINTÉTICOS da execução do script Python.
\set ON_ERROR_STOP on
BEGIN READ ONLY;
SELECT set_config('teste.agendamento_id', :'agendamento_id', true),
       set_config('teste.triagem_id', :'triagem_id', true);
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'public.agendamento'::regclass
                   AND conname = 'ex_agendamento_profissional_periodo' AND contype = 'x') THEN
        RAISE EXCEPTION 'Restrição de exclusão de horários ausente. Não publicar antes de corrigir.';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.agendamento
                   WHERE id_agendamento = current_setting('teste.agendamento_id')::bigint
                   AND status = 'CANCELADO' AND cancelado_em IS NOT NULL) THEN
        RAISE EXCEPTION 'Agendamento sintético não encontrado ou cancelamento não persistido.';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.pre_triagem
                   WHERE id_pre_triagem = current_setting('teste.triagem_id')::bigint
                   AND origem IN ('IA', 'FALLBACK')) THEN
        RAISE EXCEPTION 'Pré-triagem sintética não encontrada ou origem inválida.';
    END IF;
    IF EXISTS (SELECT 1 FROM public.agendamento a JOIN public.agendamento b
               ON a.id_agendamento < b.id_agendamento AND a.id_profissional = b.id_profissional
               AND a.inicio < b.fim AND b.inicio < a.fim
               WHERE a.status = 'CONFIRMADO' AND b.status = 'CONFIRMADO') THEN
        RAISE EXCEPTION 'Existem agendamentos confirmados sobrepostos.';
    END IF;
END $$;
SELECT conname, pg_get_constraintdef(oid) AS definicao
FROM pg_constraint
WHERE conrelid = 'public.agendamento'::regclass
  AND conname = 'ex_agendamento_profissional_periodo';
SELECT indexname, indexdef
FROM pg_indexes
WHERE schemaname = 'public' AND tablename = 'agendamento'
  AND indexname = 'uq_agendamento_horario';
-- O primeiro resultado deve mostrar a restrição EXCLUDE; o índice é complementar.
SELECT id_agendamento, status, inicio, fim, cancelado_em
FROM public.agendamento
WHERE id_agendamento = :'agendamento_id'::bigint;
SELECT id_pre_triagem, origem, id_agendamento
FROM public.pre_triagem
WHERE id_pre_triagem = :'triagem_id'::bigint;
-- Quantidade de pares confirmados sobrepostos. Esperado: zero.
SELECT count(*) AS pares_confirmados_sobrepostos
FROM public.agendamento a JOIN public.agendamento b
  ON a.id_agendamento < b.id_agendamento
  AND a.id_profissional = b.id_profissional
  AND a.inicio < b.fim AND b.inicio < a.fim
WHERE a.status = 'CONFIRMADO' AND b.status = 'CONFIRMADO';
COMMIT;
