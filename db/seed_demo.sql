-- Dados sintéticos de demonstração. Não representam profissionais ou horários reais.
-- Crie os quatro usuários pelo endpoint administrativo POST /profissionais/cadastro-completo
-- antes de executar este script. Não armazene senhas ou CPFs neste arquivo.
-- A migração db/migracao_dados_demonstrativos.sql deve ser aplicada primeiro.

BEGIN;

DO $$
DECLARE
    profissionais_ausentes TEXT;
BEGIN
    SELECT string_agg(d.email, ', ')
    INTO profissionais_ausentes
    FROM (
        VALUES
            ('ana.costa@sauderecife.com.br'),
            ('bruno.lima@sauderecife.com.br'),
            ('carla.souza@sauderecife.com.br'),
            ('demo.profissional4@sauderecife.com.br')
    ) AS d(email)
    LEFT JOIN public.usuario u
        ON LOWER(u.email) = d.email
       AND u.tipo_usuario = 'PROFISSIONAL'
       AND u.ativo = TRUE
    LEFT JOIN public.profissional p
        ON p.id_usuario = u.id_usuario
       AND p.ativo = TRUE
    WHERE p.id_profissional IS NULL;

    IF profissionais_ausentes IS NOT NULL THEN
        RAISE EXCEPTION
            'Crie e ative os profissionais demonstrativos antes do seed: %',
            profissionais_ausentes;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM public.clinica_especialidade
        WHERE id_clinica = 1 AND id_especialidade = 11
    ) OR NOT EXISTS (
        SELECT 1 FROM public.clinica_especialidade
        WHERE id_clinica = 2 AND id_especialidade = 2
    ) OR NOT EXISTS (
        SELECT 1 FROM public.clinica_especialidade
        WHERE id_clinica = 3 AND id_especialidade = 4
    ) OR NOT EXISTS (
        SELECT 1 FROM public.clinica_especialidade
        WHERE id_clinica = 2 AND id_especialidade = 1
    ) THEN
        RAISE EXCEPTION
            'Um ou mais pares demonstrativos não existem em clinica_especialidade.';
    END IF;
END $$;

WITH combinacoes_demo(email, id_clinica, id_especialidade) AS (
    VALUES
        ('ana.costa@sauderecife.com.br', 1::BIGINT, 11::BIGINT),
        ('bruno.lima@sauderecife.com.br', 2::BIGINT, 2::BIGINT),
        ('carla.souza@sauderecife.com.br', 3::BIGINT, 4::BIGINT),
        ('demo.profissional4@sauderecife.com.br', 2::BIGINT, 1::BIGINT)
)
UPDATE public.profissional p
SET demonstrativo = TRUE
FROM public.usuario u, combinacoes_demo c
WHERE p.id_usuario = u.id_usuario
  AND LOWER(u.email) = c.email;

WITH combinacoes_demo(email, id_clinica, id_especialidade) AS (
    VALUES
        ('ana.costa@sauderecife.com.br', 1::BIGINT, 11::BIGINT),
        ('bruno.lima@sauderecife.com.br', 2::BIGINT, 2::BIGINT),
        ('carla.souza@sauderecife.com.br', 3::BIGINT, 4::BIGINT),
        ('demo.profissional4@sauderecife.com.br', 2::BIGINT, 1::BIGINT)
)
INSERT INTO public.profissional_clinica (id_profissional, id_clinica, ativo)
SELECT p.id_profissional, c.id_clinica, TRUE
FROM combinacoes_demo c
JOIN public.usuario u ON LOWER(u.email) = c.email
JOIN public.profissional p ON p.id_usuario = u.id_usuario AND p.ativo
JOIN public.clinica_especialidade ce
  ON ce.id_clinica = c.id_clinica
 AND ce.id_especialidade = c.id_especialidade
ON CONFLICT (id_profissional, id_clinica)
DO UPDATE SET ativo = TRUE;

WITH combinacoes_demo(email, id_clinica, id_especialidade) AS (
    VALUES
        ('ana.costa@sauderecife.com.br', 1::BIGINT, 11::BIGINT),
        ('bruno.lima@sauderecife.com.br', 2::BIGINT, 2::BIGINT),
        ('carla.souza@sauderecife.com.br', 3::BIGINT, 4::BIGINT),
        ('demo.profissional4@sauderecife.com.br', 2::BIGINT, 1::BIGINT)
)
INSERT INTO public.profissional_especialidade (id_profissional, id_especialidade)
SELECT p.id_profissional, c.id_especialidade
FROM combinacoes_demo c
JOIN public.usuario u ON LOWER(u.email) = c.email
JOIN public.profissional p ON p.id_usuario = u.id_usuario AND p.ativo
JOIN public.clinica_especialidade ce
  ON ce.id_clinica = c.id_clinica
 AND ce.id_especialidade = c.id_especialidade
ON CONFLICT (id_profissional, id_especialidade) DO NOTHING;

WITH combinacoes_demo(email, id_clinica, id_especialidade) AS (
    VALUES
        ('ana.costa@sauderecife.com.br', 1::BIGINT, 11::BIGINT),
        ('bruno.lima@sauderecife.com.br', 2::BIGINT, 2::BIGINT),
        ('carla.souza@sauderecife.com.br', 3::BIGINT, 4::BIGINT),
        ('demo.profissional4@sauderecife.com.br', 2::BIGINT, 1::BIGINT)
),
dias_uteis AS (
    SELECT d::DATE AS data_slot
    FROM generate_series(
        CURRENT_DATE + 1,
        CURRENT_DATE + 30,
        INTERVAL '1 day'
    ) AS d
    WHERE EXTRACT(ISODOW FROM d) BETWEEN 1 AND 5
),
faixa_horaria AS (
    SELECT TIME '08:00' AS hora_inicio, TIME '08:30' AS hora_fim
),
slots AS (
    SELECT
        p.id_profissional,
        c.id_clinica,
        c.id_especialidade,
        d.data_slot,
        f.hora_inicio,
        f.hora_fim
    FROM combinacoes_demo c
    JOIN public.usuario u ON LOWER(u.email) = c.email AND u.ativo
    JOIN public.profissional p
      ON p.id_usuario = u.id_usuario
     AND p.ativo
     AND p.demonstrativo
    JOIN public.clinica clinica
      ON clinica.id_clinica = c.id_clinica
     AND clinica.ativo
    JOIN public.especialidade e
      ON e.id_especialidade = c.id_especialidade
     AND e.ativo
    JOIN public.clinica_especialidade ce
      ON ce.id_clinica = c.id_clinica
     AND ce.id_especialidade = c.id_especialidade
    CROSS JOIN dias_uteis d
    CROSS JOIN faixa_horaria f
)
INSERT INTO public.disponibilidade (
    id_profissional,
    id_clinica,
    id_especialidade,
    data,
    hora_inicio,
    hora_fim,
    ativo,
    demonstrativo
)
SELECT
    s.id_profissional,
    s.id_clinica,
    s.id_especialidade,
    s.data_slot,
    s.hora_inicio,
    s.hora_fim,
    TRUE,
    TRUE
FROM slots s
WHERE NOT EXISTS (
    SELECT 1
    FROM public.disponibilidade d
    WHERE d.id_profissional = s.id_profissional
      AND d.data = s.data_slot
      AND d.ativo
      AND d.hora_inicio < s.hora_fim
      AND d.hora_fim > s.hora_inicio
)
AND NOT EXISTS (
    SELECT 1
    FROM public.agendamento a
    WHERE a.id_profissional = s.id_profissional
      AND a.status = 'CONFIRMADO'
      AND a.inicio < ((s.data_slot + s.hora_fim) AT TIME ZONE 'America/Recife')
      AND a.fim > ((s.data_slot + s.hora_inicio) AT TIME ZONE 'America/Recife')
);

DO $$
DECLARE
    total_horarios BIGINT;
    total_clinicas BIGINT;
    total_especialidades BIGINT;
    total_profissionais BIGINT;
BEGIN
    SELECT
        COUNT(*),
        COUNT(DISTINCT d.id_clinica),
        COUNT(DISTINCT d.id_especialidade),
        COUNT(DISTINCT d.id_profissional)
    INTO
        total_horarios,
        total_clinicas,
        total_especialidades,
        total_profissionais
    FROM public.disponibilidade d
    JOIN public.profissional p ON p.id_profissional = d.id_profissional
    JOIN public.usuario u ON u.id_usuario = p.id_usuario
    WHERE d.demonstrativo
      AND d.ativo
      AND p.demonstrativo
      AND LOWER(u.email) IN (
          'ana.costa@sauderecife.com.br',
          'bruno.lima@sauderecife.com.br',
          'carla.souza@sauderecife.com.br',
          'demo.profissional4@sauderecife.com.br'
      )
      AND d.data > CURRENT_DATE
      AND d.hora_fim - d.hora_inicio = INTERVAL '30 minutes'
      AND NOT EXISTS (
          SELECT 1
          FROM public.agendamento a
          WHERE a.id_profissional = d.id_profissional
            AND a.status = 'CONFIRMADO'
            AND a.inicio < ((d.data + d.hora_fim) AT TIME ZONE 'America/Recife')
            AND a.fim > ((d.data + d.hora_inicio) AT TIME ZONE 'America/Recife')
      );

    IF total_horarios < 30
       OR total_clinicas < 2
       OR total_especialidades < 3
       OR total_profissionais < 4 THEN
        RAISE EXCEPTION
            'Seed demonstrativo incompleto: horários %, clínicas %, especialidades %, profissionais %.',
            total_horarios,
            total_clinicas,
            total_especialidades,
            total_profissionais;
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.disponibilidade a
        JOIN public.disponibilidade b
          ON b.id_profissional = a.id_profissional
         AND b.data = a.data
          AND b.id_disponibilidade <> a.id_disponibilidade
         AND b.ativo
         AND a.hora_inicio < b.hora_fim
         AND b.hora_inicio < a.hora_fim
        WHERE a.demonstrativo
          AND a.ativo
    ) THEN
        RAISE EXCEPTION
            'Há horários demonstrativos sobrepostos para o mesmo profissional.';
    END IF;
END $$;

COMMIT;
