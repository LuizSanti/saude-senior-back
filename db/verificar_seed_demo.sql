-- Deve retornar pelo menos 30 horários, 2 clínicas, 3 especialidades e 4 profissionais.
SELECT
    COUNT(*) AS horarios_futuros_30_min,
    COUNT(DISTINCT d.id_clinica) AS clinicas,
    COUNT(DISTINCT d.id_especialidade) AS especialidades,
    COUNT(DISTINCT d.id_profissional) AS profissionais,
    COUNT(*) FILTER (
        WHERE EXISTS (
            SELECT 1
            FROM public.profissional_clinica pc
            WHERE pc.id_profissional = d.id_profissional
              AND pc.id_clinica = d.id_clinica
        )
        AND EXISTS (
            SELECT 1
            FROM public.profissional_especialidade pe
            WHERE pe.id_profissional = d.id_profissional
              AND pe.id_especialidade = d.id_especialidade
        )
        AND EXISTS (
            SELECT 1
            FROM public.clinica_especialidade ce
            WHERE ce.id_clinica = d.id_clinica
              AND ce.id_especialidade = d.id_especialidade
        )
    ) AS horarios_com_vinculos_validos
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
  )
  AND NOT EXISTS (
      SELECT 1
      FROM public.disponibilidade other
      WHERE other.id_profissional = d.id_profissional
        AND other.data = d.data
        AND other.id_disponibilidade <> d.id_disponibilidade
        AND other.ativo
        AND other.hora_inicio < d.hora_fim
        AND other.hora_fim > d.hora_inicio
  );

-- A consulta GET equivalente exige data futura e modo explicitamente demonstrativo:
-- GET /disponibilidades?data=AAAA-MM-DD&demonstrativo=true
