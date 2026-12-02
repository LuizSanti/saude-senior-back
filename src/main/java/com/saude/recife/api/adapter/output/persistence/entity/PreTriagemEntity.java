package com.saude.recife.api.adapter.output.persistence.entity;

import com.saude.recife.api.domain.model.NivelPrioridade;
import com.saude.recife.api.domain.model.OrigemPreTriagem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Entity
@Table(name = "pre_triagem")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PreTriagemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pre_triagem")
    private Long id;

    @Column(name = "id_paciente", nullable = false)
    private Long idPaciente;

    @Column(name = "descricao_sintomas", nullable = false, columnDefinition = "TEXT")
    private String descricaoSintomas;

    @Column(name = "duracao", nullable = false, length = 120)
    private String duracao;

    @Column(name = "intensidade", nullable = false)
    private short intensidade;

    @Column(name = "faixa_etaria", nullable = false, length = 30)
    private String faixaEtaria;

    @Column(name = "especialidades_sugeridas", nullable = false, columnDefinition = "TEXT")
    private String especialidadesSugeridas;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_prioridade", nullable = false, length = 10)
    private NivelPrioridade nivelPrioridade;

    @Column(name = "resumo", nullable = false, columnDefinition = "TEXT")
    private String resumo;

    @Enumerated(EnumType.STRING)
    @Column(name = "origem", nullable = false, length = 10)
    private OrigemPreTriagem origem;

    @Column(name = "id_agendamento")
    private Long idAgendamento;

    @Column(name = "criado_em", nullable = false)
    private OffsetDateTime criadoEm;
}
