package com.saude.recife.api.adapter.output.persistence.repository;

import com.saude.recife.api.adapter.output.persistence.entity.PreTriagemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PreTriagemRepository extends JpaRepository<PreTriagemEntity, Long> {
    Optional<PreTriagemEntity> findByIdAndIdPaciente(Long id, Long idPaciente);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update PreTriagemEntity p
               set p.idAgendamento = :idAgendamento
             where p.id = :idPreTriagem
               and p.idPaciente = :idPaciente
               and p.idAgendamento is null
            """)
    int vincularAgendamento(@Param("idPreTriagem") Long idPreTriagem,
                           @Param("idPaciente") Long idPaciente,
                           @Param("idAgendamento") Long idAgendamento);

    @Query("""
            select p.id from PreTriagemEntity p
             where p.idAgendamento = :idAgendamento
               and p.idPaciente = :idPaciente
            """)
    Optional<Long> buscarIdPorAgendamentoEPaciente(
            @Param("idAgendamento") Long idAgendamento,
            @Param("idPaciente") Long idPaciente);
}
