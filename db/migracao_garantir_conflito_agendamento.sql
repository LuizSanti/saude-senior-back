-- Somente se a restrição estiver ausente. Testar em cópia do banco antes de produção.
-- Não altera registros; falha e reverte se houver sobreposição. Requer permissão DDL.
\set ON_ERROR_STOP on
BEGIN;
CREATE EXTENSION IF NOT EXISTS btree_gist;
LOCK TABLE public.agendamento IN ACCESS EXCLUSIVE MODE;
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'public.agendamento'::regclass
                   AND conname = 'ex_agendamento_profissional_periodo') THEN
        ALTER TABLE public.agendamento ADD CONSTRAINT ex_agendamento_profissional_periodo
            EXCLUDE USING gist (id_profissional WITH =, tstzrange(inicio, fim, '[)') WITH &&)
            WHERE (status = 'CONFIRMADO');
    ELSIF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'public.agendamento'::regclass
                   AND conname = 'ex_agendamento_profissional_periodo' AND contype = 'x') THEN
        RAISE EXCEPTION 'Restrição com nome existente mas tipo incorreto: revisão manual necessária.';
    END IF;
END $$;
COMMIT;
