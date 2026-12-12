package com.saude.recife.api.adapter.output.persistence.repository;

import com.saude.recife.api.adapter.output.persistence.entity.ProfissionalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.saude.recife.api.adapter.output.persistence.projection.ProfissionalBuscaProjection;

import java.util.List;
import java.util.Optional;

public interface ProfissionalRepository
        extends JpaRepository<ProfissionalEntity, Long> {

    List<ProfissionalEntity> findAllByDemonstrativo(boolean demonstrativo);

    Optional<ProfissionalEntity> findByIdUsuario(Long idUsuario);

    boolean existsByCpf(String cpf);

    boolean existsByIdUsuario(Long idUsuario);

    boolean existsByRegistroProfissionalAndConselhoAndUfRegistro(
            String registroProfissional,
            String conselho,
            String ufRegistro
    );

    @Query(value = """
            SELECT EXISTS (
                SELECT 1
                FROM public.profissional_clinica pc
                WHERE pc.id_profissional = :idProfissional
                  AND pc.id_clinica = :idClinica
                  AND pc.ativo = TRUE
            )
            """, nativeQuery = true)
    boolean estaVinculadoAClinica(
            @Param("idProfissional") Long idProfissional,
            @Param("idClinica") Long idClinica
    );

    @Query(value = """
            SELECT EXISTS (
                SELECT 1
                FROM public.profissional_especialidade pe
                WHERE pe.id_profissional = :idProfissional
                  AND pe.id_especialidade = :idEspecialidade
            )
            """, nativeQuery = true)
    boolean possuiEspecialidade(
            @Param("idProfissional") Long idProfissional,
            @Param("idEspecialidade") Long idEspecialidade
    );

    @Query(value = """
        SELECT DISTINCT
            p.id_profissional AS id,
            u.nome AS nome,
            p.conselho AS conselho,
            p.registro_profissional AS "registroProfissional",
            p.uf_registro AS "ufRegistro",
            c.id_clinica AS "clinicaId",
            c.nome AS "clinicaNome",
            e.id_especialidade AS "especialidadeId",
            e.nome AS "especialidadeNome"

        FROM public.profissional p

        JOIN public.usuario u
            ON u.id_usuario = p.id_usuario

        LEFT JOIN public.profissional_clinica pc
            ON pc.id_profissional = p.id_profissional
            AND pc.ativo

        LEFT JOIN public.clinica c
            ON c.id_clinica = pc.id_clinica
            AND c.ativo

        LEFT JOIN public.profissional_especialidade pe
            ON pe.id_profissional = p.id_profissional

        LEFT JOIN public.especialidade e
            ON e.id_especialidade = pe.id_especialidade
            AND e.ativo

        WHERE p.ativo
          AND u.ativo
          AND u.tipo_usuario = 'PROFISSIONAL'
          AND NOT p.demonstrativo

          AND (
              CAST(:clinicaId AS bigint) IS NULL
              OR EXISTS (
                  SELECT 1
                  FROM public.profissional_clinica fpc
                  JOIN public.clinica fc
                      ON fc.id_clinica = fpc.id_clinica
                      AND fc.ativo
                  WHERE fpc.id_profissional = p.id_profissional
                    AND fpc.ativo
                    AND fpc.id_clinica = :clinicaId
              )
          )

          AND (
              CAST(:especialidadeId AS bigint) IS NULL
              OR EXISTS (
                  SELECT 1
                  FROM public.profissional_especialidade fpe
                  JOIN public.especialidade fe
                      ON fe.id_especialidade = fpe.id_especialidade
                      AND fe.ativo
                  WHERE fpe.id_profissional = p.id_profissional
                    AND fpe.id_especialidade = :especialidadeId
              )
          )

        ORDER BY
            u.nome,
            p.id_profissional,
            c.id_clinica,
            e.id_especialidade

        """, nativeQuery = true)
    List<ProfissionalBuscaProjection> buscarCatalogo(
            @Param("clinicaId") Long clinicaId,
            @Param("especialidadeId") Long especialidadeId
    );
}