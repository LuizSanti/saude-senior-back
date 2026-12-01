-- ============================================================================
-- SCRIPT DEMONSTRATIVO (KAN-14) - NÃO CONTÉM SENHAS OU CREDENCIAIS
-- Popula vínculos de 3 profissionais e horários de 30 min (02/12 a 18/12/2026)
-- Script idempotente: pode ser executado múltiplas vezes sem duplicar registros.
-- ============================================================================

BEGIN;

-- 1. Vincular os 3 profissionais às clínicas 1, 2 e 3 (pares válidos de clinica_especialidade)
INSERT INTO public.profissional_clinica (id_profissional, id_clinica, ativo)
SELECT p.id_profissional, 1, true
FROM public.profissional p
JOIN public.usuario u ON u.id_usuario = p.id_usuario
WHERE u.email = 'ana.costa@sauderecife.com.br'
ON CONFLICT (id_profissional, id_clinica) DO UPDATE SET ativo = true;

INSERT INTO public.profissional_clinica (id_profissional, id_clinica, ativo)
SELECT p.id_profissional, 2, true
FROM public.profissional p
JOIN public.usuario u ON u.id_usuario = p.id_usuario
WHERE u.email = 'bruno.lima@sauderecife.com.br'
ON CONFLICT (id_profissional, id_clinica) DO UPDATE SET ativo = true;

INSERT INTO public.profissional_clinica (id_profissional, id_clinica, ativo)
SELECT p.id_profissional, 3, true
FROM public.profissional p
JOIN public.usuario u ON u.id_usuario = p.id_usuario
WHERE u.email = 'carla.souza@sauderecife.com.br'
ON CONFLICT (id_profissional, id_clinica) DO UPDATE SET ativo = true;

-- 2. Vincular os 3 profissionais às especialidades 11 (Fisioterapia), 2 (Alergia Respiratória) e 4 (Cardiologia)
INSERT INTO public.profissional_especialidade (id_profissional, id_especialidade)
SELECT p.id_profissional, 11
FROM public.profissional p
JOIN public.usuario u ON u.id_usuario = p.id_usuario
WHERE u.email = 'ana.costa@sauderecife.com.br'
ON CONFLICT DO NOTHING;

INSERT INTO public.profissional_especialidade (id_profissional, id_especialidade)
SELECT p.id_profissional, 2
FROM public.profissional p
JOIN public.usuario u ON u.id_usuario = p.id_usuario
WHERE u.email = 'bruno.lima@sauderecife.com.br'
ON CONFLICT DO NOTHING;

INSERT INTO public.profissional_especialidade (id_profissional, id_especialidade)
SELECT p.id_profissional, 4
FROM public.profissional p
JOIN public.usuario u ON u.id_usuario = p.id_usuario
WHERE u.email = 'carla.souza@sauderecife.com.br'
ON CONFLICT DO NOTHING;

-- 3. Gerar 78 horários de 30 minutos em dias úteis entre 2026-12-02 e 2026-12-18
-- (13 dias úteis x 3 profissionais x 2 horários de 30 min = 78 horários sem sobreposição)
WITH dias_uteis AS (
  SELECT d::date AS data_slot
  FROM generate_series('2026-12-02'::date, '2026-12-18'::date, '1 day'::interval) d
  WHERE EXTRACT(ISODOW FROM d) BETWEEN 1 AND 5
),
faixas_horarias AS (
  SELECT '08:00:00'::time AS hora_inicio, '08:30:00'::time AS hora_fim
  UNION ALL
  SELECT '08:30:00'::time AS hora_inicio, '09:00:00'::time AS hora_fim
),
combinacoes_demo AS (
  SELECT p.id_profissional, 1::bigint AS id_clinica, 11::bigint AS id_especialidade
  FROM public.profissional p
  JOIN public.usuario u ON u.id_usuario = p.id_usuario
  WHERE u.email = 'ana.costa@sauderecife.com.br'
  UNION ALL
  SELECT p.id_profissional, 2::bigint AS id_clinica, 2::bigint AS id_especialidade
  FROM public.profissional p
  JOIN public.usuario u ON u.id_usuario = p.id_usuario
  WHERE u.email = 'bruno.lima@sauderecife.com.br'
  UNION ALL
  SELECT p.id_profissional, 3::bigint AS id_clinica, 4::bigint AS id_especialidade
  FROM public.profissional p
  JOIN public.usuario u ON u.id_usuario = p.id_usuario
  WHERE u.email = 'carla.souza@sauderecife.com.br'
)
INSERT INTO public.disponibilidade (
  id_profissional,
  id_clinica,
  id_especialidade,
  data,
  hora_inicio,
  hora_fim,
  ativo
)
SELECT
  c.id_profissional,
  c.id_clinica,
  c.id_especialidade,
  du.data_slot,
  fh.hora_inicio,
  fh.hora_fim,
  true
FROM combinacoes_demo c
CROSS JOIN dias_uteis du
CROSS JOIN faixas_horarias fh
WHERE NOT EXISTS (
  SELECT 1
  FROM public.disponibilidade disp
  WHERE disp.id_profissional = c.id_profissional
    AND disp.data = du.data_slot
    AND disp.hora_inicio < fh.hora_fim
    AND disp.hora_fim > fh.hora_inicio
);

COMMIT;