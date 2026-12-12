package com.saude.recife.api.adapter.output.persistence.repository;

import com.saude.recife.api.adapter.output.persistence.entity.DisponibilidadeEntity;
import com.saude.recife.api.adapter.output.persistence.projection.DisponibilidadeDetalhadaProjection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

    public interface DisponibilidadeRepository
            extends JpaRepository<DisponibilidadeEntity, Long> {

        List<DisponibilidadeEntity> findByIdProfissionalOrderByDataAscHoraInicioAsc(
                Long idProfissional
        );

        Optional<DisponibilidadeEntity> findByIdAndIdProfissional(
                Long id,
                Long idProfissional
        );

        @Query(value = """
        SELECT
            d.id_disponibilidade AS "id",
            d.data AS "data",
            d.hora_inicio AS "horaInicio",
            d.hora_fim AS "horaFim",

            c.id_clinica AS "clinicaId",
            c.nome AS "clinicaNome",

            p.id_profissional AS "profissionalId",
            u.nome AS "profissionalNome",

            e.id_especialidade AS "especialidadeId",
            e.nome AS "especialidadeNome",
            d.demonstrativo AS "demonstrativo"

        FROM public.disponibilidade d

        JOIN public.profissional p
          ON p.id_profissional = d.id_profissional
         AND p.ativo = TRUE
         AND p.demonstrativo = :demonstrativo

        JOIN public.usuario u
          ON u.id_usuario = p.id_usuario
         AND u.ativo = TRUE

        JOIN public.clinica c
          ON c.id_clinica = d.id_clinica
         AND c.ativo = TRUE

        JOIN public.especialidade e
          ON e.id_especialidade = d.id_especialidade
         AND e.ativo = TRUE

        WHERE d.data = :data
          AND d.ativo = TRUE
          AND d.demonstrativo = :demonstrativo

          AND (
              CAST(:clinicaId AS bigint) IS NULL
              OR d.id_clinica = :clinicaId
          )

          AND (
              CAST(:especialidadeId AS bigint) IS NULL
              OR d.id_especialidade = :especialidadeId
          )

          AND (
              CAST(:profissionalId AS bigint) IS NULL
              OR d.id_profissional = :profissionalId
          )

          AND EXISTS (
              SELECT 1
              FROM public.profissional_clinica pc
              WHERE pc.id_profissional = d.id_profissional
                AND pc.id_clinica = d.id_clinica
                AND pc.ativo = TRUE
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

          AND NOT EXISTS (
              SELECT 1
              FROM public.agendamento a
              WHERE a.id_profissional = d.id_profissional
                AND a.status = 'CONFIRMADO'
                AND a.inicio <
                    ((d.data + d.hora_fim)
                    AT TIME ZONE 'America/Recife')
                AND a.fim >
                    ((d.data + d.hora_inicio)
                    AT TIME ZONE 'America/Recife')
          )

        ORDER BY d.hora_inicio
        """, nativeQuery = true)
        List<DisponibilidadeDetalhadaProjection> consultar(
                @Param("data") LocalDate data,
                @Param("clinicaId") Long clinicaId,
                @Param("especialidadeId") Long especialidadeId,
                @Param("profissionalId") Long profissionalId,
                @Param("demonstrativo") boolean demonstrativo
        );

        @Query(value = """
                SELECT EXISTS (
                    SELECT 1
                    FROM public.disponibilidade d
                    JOIN public.profissional p
                      ON p.id_profissional = d.id_profissional
                     AND p.ativo = TRUE
                    JOIN public.clinica c
                      ON c.id_clinica = d.id_clinica
                     AND c.ativo = TRUE
                    JOIN public.especialidade e
                      ON e.id_especialidade = d.id_especialidade
                     AND e.ativo = TRUE
                    WHERE d.id_disponibilidade = :idDisponibilidade
                      AND d.ativo = TRUE
                      AND EXISTS (
                          SELECT 1 FROM public.profissional_clinica pc
                          WHERE pc.id_profissional = d.id_profissional
                            AND pc.id_clinica = d.id_clinica
                            AND pc.ativo = TRUE
                      )
                      AND EXISTS (
                          SELECT 1 FROM public.profissional_especialidade pe
                          WHERE pe.id_profissional = d.id_profissional
                            AND pe.id_especialidade = d.id_especialidade
                      )
                      AND EXISTS (
                          SELECT 1 FROM public.clinica_especialidade ce
                          WHERE ce.id_clinica = d.id_clinica
                            AND ce.id_especialidade = d.id_especialidade
                      )
                )
                """, nativeQuery = true)
        boolean possuiAssociacoesValidas(
                @Param("idDisponibilidade") Long idDisponibilidade
        );

        @Query("""
            SELECT COUNT(d)
            FROM DisponibilidadeEntity d
            WHERE d.idProfissional = :profissionalId
              AND d.data = :data
              AND d.ativo = true
              AND d.horaInicio < :horaFim
              AND d.horaFim > :horaInicio
            """)
        long contarSobreposicoes(
                @Param("profissionalId") Long profissionalId,
                @Param("data") LocalDate data,
                @Param("horaInicio") LocalTime horaInicio,
                @Param("horaFim") LocalTime horaFim
        );

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT d FROM DisponibilidadeEntity d WHERE d.id = :id")
        Optional<DisponibilidadeEntity> buscarPorIdComBloqueio(@Param("id") Long id);
    }

