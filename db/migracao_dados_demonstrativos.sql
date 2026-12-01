-- Marca profissionais, disponibilidades e agendamentos demonstrativos.
-- Execute antes de db/seed_demo.sql em bancos existentes.
BEGIN;

ALTER TABLE public.profissional
    ADD COLUMN IF NOT EXISTS demonstrativo BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE public.disponibilidade
    ADD COLUMN IF NOT EXISTS demonstrativo BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE public.agendamento
    ADD COLUMN IF NOT EXISTS demonstrativo BOOLEAN NOT NULL DEFAULT FALSE;

COMMIT;
