-- Consultas somente leitura para validar db/pre_triagem.sql.

-- A tabela e as colunas devem existir com os tipos esperados.
SELECT
    table_name,
    column_name,
    data_type,
    is_nullable
FROM information_schema.columns
WHERE table_schema = 'public'
  AND table_name = 'pre_triagem'
ORDER BY ordinal_position;

-- Confere as chaves estrangeiras e os CHECKs instalados.
SELECT
    constraint_name,
    constraint_type
FROM information_schema.table_constraints
WHERE table_schema = 'public'
  AND table_name = 'pre_triagem'
ORDER BY constraint_type, constraint_name;

-- Mostra o volume armazenado sem expor descrições ou outros dados de saúde.
SELECT COUNT(*) AS total_pre_triagens
FROM public.pre_triagem;

-- Deve retornar zero linhas: paciente e agendamento relacionados devem existir.
SELECT pt.id_pre_triagem
FROM public.pre_triagem pt
LEFT JOIN public.paciente p ON p.id_paciente = pt.id_paciente
LEFT JOIN public.agendamento a ON a.id_agendamento = pt.id_agendamento
WHERE p.id_paciente IS NULL
   OR (pt.id_agendamento IS NOT NULL AND a.id_agendamento IS NULL);

-- Deve retornar zero linhas caso as restrições de domínio estejam íntegras.
SELECT id_pre_triagem
FROM public.pre_triagem
WHERE intensidade NOT BETWEEN 1 AND 5
   OR nivel_prioridade NOT IN ('BAIXA', 'MEDIA', 'ALTA')
   OR origem NOT IN ('IA', 'FALLBACK');
