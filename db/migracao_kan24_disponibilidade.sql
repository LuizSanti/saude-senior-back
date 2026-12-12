-- KAN-24: aplicar em banco local ou homologacao apos backup e revisao.
-- Nao remove nem corrige registros automaticamente. Sobreposicoes impedem a migracao.
BEGIN;
CREATE EXTENSION IF NOT EXISTS btree_gist;
LOCK TABLE public.disponibilidade IN ACCESS EXCLUSIVE MODE;
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'public.disponibilidade'::regclass
          AND conname = 'ex_disponibilidade_profissional_periodo'
    ) THEN
        ALTER TABLE public.disponibilidade
        ADD CONSTRAINT ex_disponibilidade_profissional_periodo
        EXCLUDE USING gist (
            id_profissional WITH =,
            tsrange(data + hora_inicio, data + hora_fim, '[)') WITH &&
        ) WHERE (ativo = TRUE);
    END IF;
END $$;
COMMIT;
